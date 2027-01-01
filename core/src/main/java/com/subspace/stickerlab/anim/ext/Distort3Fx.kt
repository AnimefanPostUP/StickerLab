package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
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

/** Rubber sheet: a smooth pull (0..1) then an elastic snap back that wobbles to rest at [q] = 1; it lets go at [grab]. */
fun d3RubberE(q: Float, grab: Float, bounces: Float): Float =
    if (q < grab) { val k = q / grab; k * k * (3f - 2f * k) }
    else { val k = (q - grab) / (1f - grab); exp(-4f * k) * cos(TAU * bounces * k) * (1f - k) }

/** Egg shape bulge: (direction of the swollen end x, y, how far it is swollen) by its "motion". */
fun d3Egg(g: Gx): FloatArray {
    val a = Math.toRadians(g.p("angle").toDouble()).toFloat()
    val ph = when (g.i("motion")) { 1 -> a + 0.9f * sin(TAU * g.sp * g.t); 2 -> a; else -> TAU * g.sp * g.t + a }
    return floatArrayOf(cos(ph), sin(ph), if (g.i("motion") == 2) g.pulse(g.sp) else 1f)
}

/** Shatter drift: the direction (radians) all shards go in by "way" (0 = each its own). */
fun d3Way(way: Int): Float = when (way) { 1 -> -PIF / 2f; 2 -> PIF / 2f; 3 -> PIF; else -> 0f }

/** Hand tremor: this frame's offset (x, y, px) and turn (radians), from [Gx.step]-held random twitches. */
fun d3Tremor(g: Gx): FloatArray {
    val nt = g.i("twitches").coerceAtLeast(1)
    val s = g.step(nt)
    val live = g.hash(s, 51) < g.p("often")
    val fine = g.amt * 0.004f * g.u
    var dx = fine * g.tnoise(nt, 0.3f); var dy = fine * g.tnoise(nt, 0.71f); var th = 0f
    if (live) {
        dx += (g.hash(s, 52) - 0.5f) * 2f * g.amt * 0.025f * g.u
        dy += (g.hash(s, 53) - 0.5f) * 2f * g.amt * 0.025f * g.u
        th = (g.hash(s, 54) - 0.5f) * g.amt * 0.05f * g.p("twist")
    }
    val axis = g.i("axis"); if (axis == 1) dy = 0f else if (axis == 2) dx = 0f
    return floatArrayOf(dx, dy, th)
}

/** Smoke warp: the stream function (two octaves, the second turning the other way). */
private fun Gx.d3Psi(xx: Float, yy: Float, ox: Float, oy: Float, fine: Float): Float =
    noise(xx + ox, yy + oy, 81) + fine * noise(2f * xx - oy, 2f * yy + ox, 82)

/** Cathedral glass: the height of the lumps. */
private fun Gx.d3Lump(xx: Float, yy: Float, ox: Float, oy: Float): Float =
    noise(xx + ox, yy + oy, 121) + 0.4f * noise(xx * 2.3f + 3.1f, yy * 2.3f + 7.7f, 122)

/** Distort effects, set 3: pulls, slats and tiles, jitters and textured glass. */
fun GenReg.distort3Fx() {
    val D = EffectGroup.DISTORT

    // ---- pulls and pinches -------------------------------------------------------------------------
    fx(
        EffectType.RUBBER_SHEET, "Rubber sheet pull", D, "A point is pulled away as if on stretchy fabric, then snaps back and wobbles.",
        listOf(amount(def = 0.6f), size("Reach", 0.4f), ang("angle", "Direction", -30f), speed("Pulls", 1, 6, 1),
            f("grab", "Lets go at", 0.1f, 0.9f, 0.45f), f("bounces", "Bounces", 0f, 5f, 1.25f)),
        warp {
            val e = d3RubberE(fr(sp * t), p("grab"), p("bounces")); val ar = Math.toRadians(p("angle").toDouble()).toFloat()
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
        EffectType.PIN_PUCKER, "Pull pin pucker", D, "The image gathers into creases toward a point, like cloth pinched by a pin.",
        listOf(amount(def = 0.6f), n("creases", "Creases", 3, 16, 7, TrackHint.PLAIN), size("Reach", 0.5f), speed("Puckers", 1, 6, 1),
            ang("angle", "Turn creases", 0f), f("swirl", "Swirl", -1f, 1f, 0f), warpShade()),
        warpT {
            val k = amt * 0.7f * pulse(sp); val rr = ((0.3f + p("size") * 1.2f) * rad).coerceAtLeast(2f)
            val nc = i("creases").coerceAtLeast(1).toFloat(); val a0 = Math.toRadians(p("angle").toDouble()).toFloat(); val sw = p("swirl") * PIF * pulse(sp)
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
                if (r > 0.01f && r < rr) {
                    val th = atan2(dy, dx); val f = 1f - r / rr; val wg = f * f
                    val cr = cos(nc * (th - a0))
                    val gg = k * wg * (1f + 0.6f * cr)
                    val th2 = th + k * wg * 0.15f * sin(nc * (th - a0)) + sw * wg
                    val r2 = r * (1f + gg)
                    o[0] = cx + r2 * cos(th2); o[1] = cy + r2 * sin(th2)
                    o[3] = -0.2f * k * wg * (0.5f + 0.5f * cr)
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.BOWTIE_PINCH, "Bowtie pinch", D, "Squeezes in at the middle into an hourglass shape, then lets go.",
        listOf(amount(def = 0.6f), size("Waist height", 0.35f), speed("Pinches", 1, 6, 1), warpTurn("Angle"), b("flip", "Bulge instead", false)),
        warpT {
            val k = amt * 0.9f * pulse(sp) * (if (i("flip") == 1) -0.7f else 1f); val hb = ((0.1f + p("size") * 0.9f) * rad).coerceAtLeast(2f)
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
        EffectType.EGG_BULGE, "Egg shape bulge", D, "One end swells like an egg, and the swollen end turns around the center.",
        listOf(amount(def = 0.6f), size("Bulge size", 0.5f), speed("Turns", 1, 4, 1),
            ch("motion", "Swollen end", 0, "Goes around", "Swings", "Swells in place"), ang("angle", "Angle", 0f)),
        warp {
            val egg = d3Egg(this); val ex = egg[0]; val ey = egg[1]; val big = egg[2]
            val rr = ((0.6f + p("size") * 0.8f) * rad).coerceAtLeast(2f); val k = amt * 0.8f * big
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy
                var side = cl(0.5f + (dx * ex + dy * ey) / rr); side *= side
                val wg = side * exp(-1.5f * (dx * dx + dy * dy) / (rr * rr))
                val s = 1f + k * wg
                o[0] = cx + dx / s; o[1] = cy + dy / s
                o[3] = 0.12f * amt * big * wg
            }
        },
        anchor = "Center", clip = false,
    )

    // ---- slats, strips and tiles -------------------------------------------------------------------
    fx(
        EffectType.VENETIAN_SLIDE, "Venetian slide", D, "Horizontal slats tilt like blinds and slide alternately left and right.",
        listOf(amount(def = 0.6f), n("slats", "Slats", 3, 24, 8, TrackHint.PLAIN), speed("Slides", 1, 6, 1),
            f("slide", "Slide", 0f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), warpTurn("Angle"), warpShade()),
        warpT {
            val sh = bounds.height().coerceAtLeast(1f) / i("slats").coerceAtLeast(1); val top = bounds.top
            val c = cos(amt * 1.1f * pulse(sp)); val a = amt * 0.12f * u * p("slide") * sin(TAU * sp * t)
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
        EffectType.COLUMN_DROP, "Column drop", D, "Vertical strips fall by different amounts and rise back again.",
        listOf(amount(def = 0.6f), n("strips", "Strips", 3, 32, 10, TrackHint.PLAIN), speed("Drops", 1, 6, 1), seed(),
            ch("order", "Order", 0, "Random", "One after another", "From the middle out", "Every other one"), warpTurn("Direction")),
        warpT {
            val bw = bounds.width().coerceAtLeast(1f); val ns = i("strips").coerceAtLeast(1)
            val q = fr(sp * t); val order = i("order"); val md = amt * 0.5f * bounds.height()
            WarpFn { x, y, o ->
                val si = floor((x - bounds.left) / bw * ns).toInt()
                val hi = hash(si, 11)
                val late = when (order) { 1 -> cl((si + 0.5f) / ns); 2 -> cl(abs((si + 0.5f) / ns * 2f - 1f)); 3 -> (si and 1).toFloat(); else -> hash(si, 12) }
                val lq = cl((q - late * 0.4f) / 0.6f)
                val e = sin(PIF * lq); val e2 = e * e
                o[1] = y - md * (0.3f + 0.7f * hi) * e2
                o[3] = -0.1f * amt * e2 * hi
            }
        },
        clip = false,
    )
    fx(
        EffectType.STAIRCASE_SHIFT, "Staircase shift", D, "Rows shift sideways in a stepped diagonal, like a staircase.",
        listOf(amount(def = 0.5f), size("Step height", 0.25f), speed("Shifts", 1, 6, 1),
            ch("steps", "Steps", 0, "Diagonal", "Zigzag", "Arrow"), warpTurn("Angle")),
        warpT {
            val rh = ((0.03f + p("size") * 0.25f) * u).coerceAtLeast(2f)
            val a = amt * 0.5f * rh * sin(TAU * sp * t); val steps = i("steps")
            WarpFn { x, y, o ->
                val rc = floor((y - cy) / rh + 0.5f)
                val q = rc - 4f * floor(rc / 4f)
                o[0] = x - a * when (steps) { 1 -> 2f * (if (q < 1.5f) q else 2f - q); 2 -> abs(rc); else -> rc }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.SHATTER_DRIFT, "Shatter drift", D, "Irregular shards drift and turn slightly out of alignment, cracks showing between them.",
        listOf(amount(def = 0.5f), size("Shard size", 0.4f), speed("Drifts", 1, 6, 1), seed(),
            ch("way", "Shards go", 0, "All ways", "Up", "Down", "Left", "Right"), f("gap", "Crack width", 0.2f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), warpShade()),
        warpT {
            val cs = ((0.12f + p("size") * 0.6f) * rad).coerceAtLeast(4f); val pl = pulse(sp)
            val a = amt * 0.12f * rad * pl; val rot = amt * 0.15f * pl; val way = i("way"); val base = d3Way(way); val crack = 0.06f * p("gap")
            WarpFn { x, y, o ->
                val v = vor(x + 0.55f * y, y * 1.2f, cs, 3)
                val id = v[2]; val edge = v[1]
                val an = if (way == 0) id * TAU * 5f else base + (id - 0.5f) * 0.8f; val mg = 0.4f + 0.6f * fr(id * 7.3f)
                val th = -rot * (fr(id * 3.7f) - 0.5f); val ca = cos(th); val sa = sin(th)
                val dx = x - cx; val dy = y - cy
                o[0] = cx + dx * ca - dy * sa - cos(an) * a * mg
                o[1] = cy + dx * sa + dy * ca - sin(an) * a * mg
                o[3] = (fr(id * 11.3f) - 0.5f) * 0.16f * amt * pl - 0.3f * amt * pl * (1f - sm(0f, crack, edge))
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.VORONOI_SLIDE, "Voronoi slide", D, "Irregular cells each slide back and forth in their own direction.",
        listOf(amount(def = 0.5f), size("Cell size", 0.45f), speed("Slides", 1, 6, 1), seed(),
            ch("way", "Cells slide", 0, "All ways", "Sideways", "Up and down"), f("border", "Cell borders", 0f, 1f, 0f)),
        warp {
            val cs = ((0.15f + p("size") * 0.8f) * rad).coerceAtLeast(4f); val a = amt * 0.15f * rad; val way = i("way"); val border = p("border") * 0.6f
            WarpFn { x, y, o ->
                val v = vor(x, y, cs, 5); val id = v[2]; val edge = v[1]
                val an = when (way) { 1 -> 0f; 2 -> PIF / 2f; else -> id * TAU * 3f }
                val m = sin(TAU * (sp * t + fr(id * 17.1f)))
                o[0] = x - a * m * cos(an); o[1] = y - a * m * sin(an)
                o[3] = 0.06f * amt * m * cos(an)
                if (border > 0f) o[3] -= border * (1f - sm(0.02f, 0.08f, edge))
            }
        },
        clip = false,
    )
    fx(
        EffectType.TILE_ROTATE, "Tile rotation", D, "The image splits into grid squares that each turn, in a wave across the grid.",
        listOf(amount(def = 0.6f), size("Tile size", 0.35f), speed("Waves", 1, 6, 1),
            ch("order", "Order", 0, "Diagonal wave", "All together", "From the middle", "Random"), f("gap", "Gaps", 0f, 0.6f, 0f, TrackHint.WIDTH), warpShade()),
        warpT {
            val ts = ((0.1f + p("size") * 0.6f) * rad).coerceAtLeast(4f); val mt = amt * PIF * 0.5f; val hs = ts * 0.5f + 0.5f - p("gap") * 0.5f * ts
            val order = i("order"); val bcx = bounds.centerX(); val bcy = bounds.centerY()
            WarpFn { x, y, o ->
                val ix = floor((x - bounds.left) / ts); val iy = floor((y - bounds.top) / ts)
                val tcx = bounds.left + (ix + 0.5f) * ts; val tcy = bounds.top + (iy + 0.5f) * ts
                val late = when (order) {
                    1 -> 0f
                    2 -> sqrt((tcx - bcx) * (tcx - bcx) + (tcy - bcy) * (tcy - bcy)) / ts
                    3 -> hash(ix.toInt(), iy.toInt(), 9) * 10f
                    else -> ix + iy
                }
                val th = mt * sin(TAU * sp * t - late * 0.6f); val ca = cos(th); val sa = sin(th)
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
        EffectType.BRICK_OFFSET, "Brick offset", D, "Every other row shifts by half a brick, like a brick wall, with the joints showing.",
        listOf(amount(def = 0.6f), size("Brick size", 0.35f), speed("Shifts", 1, 6, 1),
            ch("way", "Rows move", 0, "Every other one", "Against each other"), warpTurn("Angle"), warpShade("Joints")),
        warpT {
            val bh = ((0.06f + p("size") * 0.35f) * u).coerceAtLeast(3f); val bwd = bh * 2.2f
            val e0 = pulse(sp); val e = e0 * e0 * (3f - 2f * e0)
            val sh = amt * 0.5f * bwd * e; val mw = bh * 0.08f + 0.5f; val other = if (i("way") == 1) -sh else 0f
            WarpFn { x, y, o ->
                val ry = y - bounds.top; val r = floor(ry / bh).toInt()
                val off = if (r and 1 == 1) sh else other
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
        EffectType.PIXEL_DRIFT_UP, "Pixel drift up", D, "Little blocks of pixels slowly rise and fade, as if the image were evaporating.",
        listOf(amount(def = 0.6f), size("Pixel size", 0.2f), speed("Rises", 1, 4, 1), seed(),
            warpTurn("Direction"), f("sway", "Sway", 0f, 12f, 1f, TrackHint.PLAIN, "×%.2f")),
        warpT {
            val cs = ((0.008f + p("size") * 0.05f) * u).coerceAtLeast(1f)
            val dist = amt * 0.25f * rad; val sway = cs * 0.5f * p("sway"); val dens = 0.04f + 0.2f * amt
            WarpFn { x, y, o ->
                val ix = floor(x / cs).toInt(); val iy = floor(y / cs).toInt()
                val hh = hash(ix, iy, 21)
                if (hh < dens) {
                    val q = fr(sp * t + hash(ix, iy, 22))
                    o[1] = y + dist * q * (0.4f + 0.6f * hash(ix, iy, 23))
                    o[0] = x + sin(q * TAU + hh * 9f) * sway
                    o[2] = 1f - q
                }
            }
        },
        clip = false,
    )
    fx(
        EffectType.EDGE_CRAWL, "Edge crawl", D, "The outer parts wiggle while the middle holds still, so the outline crawls on its own.",
        listOf(amount(def = 0.6f), size("Edge band", 0.4f), speed("Crawls", 1, 8, 2), seed(),
            f("grain", "Wiggle size", 0.3f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), ch("band", "Still middle", 0, "Oval", "Box")),
        warp {
            val bcx = bounds.centerX(); val bcy = bounds.centerY()
            val hx = (bounds.width() * 0.5f).coerceAtLeast(1f); val hy = (bounds.height() * 0.5f).coerceAtLeast(1f)
            val inner = 0.9f - 0.6f * p("size"); val box = i("band") == 1; val sc = (0.05f * u * p("grain")).coerceAtLeast(1f); val a = amt * 0.06f * u
            val ox = 1.5f * cos(TAU * sp * t); val oy = 1.5f * sin(TAU * sp * t)
            WarpFn { x, y, o ->
                val ex = (x - bcx) / hx; val ey = (y - bcy) / hy
                val wg = sm(inner, 0.95f, if (box) max(abs(ex), abs(ey)) else sqrt(ex * ex + ey * ey))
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
        EffectType.NOISE_SCRUB, "Noise scrub", D, "A fine grainy warp rubbing back and forth, as if scrubbed with a rough cloth.",
        listOf(amount(def = 0.5f), size("Grain", 0.3f), ang("angle", "Direction", 0f), speed("Scrubs", 1, 8, 3),
            f("streak", "Streak length", 0.5f, 16f, 4f, TrackHint.WIDTH), f("swing", "Rubbing length", 0f, 12f, 3f)),
        warp {
            val sc = ((0.004f + p("size") * 0.03f) * u).coerceAtLeast(0.8f)
            val ar = Math.toRadians(p("angle").toDouble()).toFloat(); val dx = cos(ar); val dy = sin(ar)
            val streak = p("streak"); val sw = p("swing") * sin(TAU * sp * t); val a = amt * 0.05f * u
            WarpFn { x, y, o ->
                val al = (x * dx + y * dy) / (sc * streak) + sw; val ac = (-x * dy + y * dx) / sc
                val n1 = noise(al, ac, 41) - 0.5f; val n2 = noise(al + 5.1f, ac + 2.7f, 42) - 0.5f
                o[0] = x + a * (n1 * dx - n2 * dy * 0.5f)
                o[1] = y + a * (n1 * dy + n2 * dx * 0.5f)
                o[3] = 0.08f * amt * n1
            }
        },
        clip = false,
    )
    fx(
        EffectType.HAND_TREMOR, "Hand tremor", D, "A fine, quick twitch at irregular moments, like a shaky hand holding the picture.",
        listOf(amount(def = 0.5f), n("twitches", "Twitches / loop", 6, 48, 20, TrackHint.PLAIN), seed(),
            ch("axis", "Shakes", 0, "All ways", "Sideways", "Up and down"), f("twist", "Twisting", 0f, 5f, 1f, TrackHint.ANGLE, "×%.2f"), f("often", "How often it twitches", 0f, 1f, 0.65f)),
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
        EffectType.BOIL_RADIAL, "Boil wobble radial", D, "The outline wobbles in and out from the center, changing every few frames like hand-drawn boil.",
        listOf(amount(def = 0.5f), n("boils", "Boils / loop", 2, 24, 8, TrackHint.PLAIN), size("Lumpiness", 0.4f), seed(),
            ch("way", "Wobbles", 0, "In and out", "Around", "Both"), f("still", "Still middle", 0.01f, 1.5f, 0.3f, TrackHint.WIDTH), warpShade()),
        warpT {
            val so = step(i("boils").coerceAtLeast(1)) * 7
            val sc = ((0.15f + (1f - p("size")) * 0.6f) * rad).coerceAtLeast(2f); val a = amt * 0.16f * rad; val r0 = rad * p("still"); val way = i("way")
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
                if (r > 0.01f) {
                    val nv = noise(x / sc, y / sc, 61 + so) - 0.5f
                    val dr = a * nv * cl(r / r0)
                    if (way != 1) { o[0] = cx + dx * (r - dr) / r; o[1] = cy + dy * (r - dr) / r }
                    if (way != 0) { o[0] -= dy * dr / r; o[1] += dx * dr / r }
                    o[3] = 0.15f * amt * nv
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        EffectType.CRINKLE_WARP, "Paper crinkle warp", D, "Sharp little folds, as if the picture were printed on a crumpled sheet.",
        listOf(amount(def = 0.6f), size("Fold size", 0.35f), speed("Crumples", 0, 6, 0), seed(),
            f("long", "Long folds", 1f, 8f, 1f, TrackHint.WIDTH, "×%.1f"), warpTurn("Fold angle"), warpShade()),
        warpT {
            val sc = ((0.06f + p("size") * 0.4f) * rad).coerceAtLeast(2f); val k = 0.35f + 0.65f * pulse(sp)
            val a = amt * 0.12f * rad * k; val long = p("long")
            WarpFn { x, y, o ->
                val xx = x / sc / long; val yy = y / sc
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
        EffectType.SMOKE_WARP, "Smoke warp", D, "Slow curling displacement from flowing noise, like the image seen through smoke.",
        listOf(amount(def = 0.6f), size("Curl size", 0.5f), speed("Swirls", 1, 4, 1), seed(),
            f("fine", "Small curls", 0f, 1.5f, 0.5f), f("flow", "Flow", 0f, 4f, 1f, TrackHint.PLAIN, "×%.2f")),
        warp {
            val sc = ((0.15f + p("size") * 0.8f) * rad).coerceAtLeast(2f); val a = amt * 0.12f * rad
            val fine = p("fine"); val flow = 1.2f * p("flow")
            val ox = flow * cos(TAU * sp * t); val oy = flow * sin(TAU * sp * t); val ep = 0.35f
            WarpFn { x, y, o ->
                val xx = x / sc; val yy = y / sc
                val gx = (d3Psi(xx + ep, yy, ox, oy, fine) - d3Psi(xx - ep, yy, ox, oy, fine)) / (2f * ep)
                val gy = (d3Psi(xx, yy + ep, ox, oy, fine) - d3Psi(xx, yy - ep, ox, oy, fine)) / (2f * ep)
                o[0] = x + a * gy; o[1] = y - a * gx
                o[3] = 0.05f * amt * (gx + gy)
            }
        },
        clip = false,
    )
    fx(
        EffectType.OIL_SWIRL_WARP, "Oil swirl warp", D, "Marbled swirling flows that keep folding into each other, like oil on water.",
        listOf(amount(def = 0.6f), size("Swirl size", 0.5f), speed("Swirls", 1, 4, 1), seed(),
            f("fold", "Folding", 0f, 9f, 3f), f("flow", "Flow", 0f, 4f, 1f, TrackHint.PLAIN, "×%.2f"), warpShade()),
        warpT {
            val sc = ((0.2f + p("size") * 0.9f) * rad).coerceAtLeast(2f); val a = amt * 0.12f * rad
            val an = TAU * sp * t; val fold = p("fold"); val fl = 1.3f * p("flow")
            val o1x = fl * cos(an); val o1y = fl * sin(an); val o2x = fl * cos(1f - an); val o2y = fl * sin(1f - an)
            WarpFn { x, y, o ->
                val xx = x / sc; val yy = y / sc
                val n1 = noise(xx + o1x, yy + o1y, 91) - 0.5f; val n2 = noise(xx + 5.2f + o1x, yy + 1.3f + o1y, 92) - 0.5f
                val x2 = xx + fold * n1; val y2 = yy + fold * n2
                val m1 = noise(x2 + o2x, y2 + o2y, 93) - 0.5f; val m2 = noise(x2 + 1.7f + o2x, y2 + 9.2f + o2y, 94) - 0.5f
                o[0] = x + a * (2f * m1 + n1); o[1] = y + a * (2f * m2 + n2)
                o[3] = 0.1f * amt * (m1 - m2)
            }
        },
        clip = false,
    )
    fx(
        EffectType.UNDERWATER_WOBBLE, "Underwater wobble", D, "A slow, broad lens shimmer with soft caustic light, like looking through a pool.",
        listOf(amount(def = 0.5f), size("Wave scale", 0.5f), speed("Waves", 1, 4, 1),
            ch("axis", "Sways", 0, "All ways", "Sideways", "Up and down"), warpShade("Light ripples")),
        warpT {
            val lam = ((0.3f + p("size") * 1.2f) * rad).coerceAtLeast(4f); val kf = TAU / lam
            val ph = TAU * sp * t; val a = amt * 0.035f * rad; val axis = i("axis")
            val k2 = kf * 1.13f; val k3 = kf * 0.87f
            WarpFn { x, y, o ->
                val p1 = kf * x + ph; val p2 = k2 * (-0.5f * x + 0.866f * y) - ph; val p3 = k3 * (-0.5f * x - 0.866f * y) + 2f * ph
                val c1 = cos(p1); val c2 = cos(p2); val c3 = cos(p3)
                val gx = kf * c1 - 0.5f * k2 * c2 - 0.5f * k3 * c3
                val gy = 0.866f * k2 * c2 - 0.866f * k3 * c3
                if (axis != 2) o[0] = x + a * gx / kf
                if (axis != 1) o[1] = y + a * gy / kf
                val hs = sin(p1) + sin(p2) + sin(p3)
                o[3] = 0.12f * amt * (max(0f, hs - 1f) * 0.8f - 0.15f)
            }
        },
        clip = false,
    )

    // ---- textured glass ----------------------------------------------------------------------------
    fx(
        EffectType.FOGGY_GLASS_WARP, "Foggy glass warp", D, "Soft frosted refraction: fine grainy offsets plus slow small waves, slightly brightened.",
        listOf(amount(def = 0.5f), size("Frost", 0.4f), speed("Drift", 0, 4, 1), seed(),
            f("wave", "Slow waves", 0f, 10f, 1f, TrackHint.PLAIN, "×%.2f"), f("milk", "Milkiness", -0.5f, 0.8f, 0.06f, TrackHint.EXPOSURE)),
        warp {
            val sc = ((0.01f + p("size") * 0.06f) * u).coerceAtLeast(1f); val sc2 = sc * 6f
            val a = amt * 0.02f * u; val a2 = amt * 0.015f * u * p("wave"); val milk = p("milk")
            val ox = 1.2f * cos(TAU * sp * t); val oy = 1.2f * sin(TAU * sp * t)
            WarpFn { x, y, o ->
                val f1 = noise(x / sc, y / sc, 101) - 0.5f; val f2 = noise(x / sc + 3.7f, y / sc + 8.1f, 102) - 0.5f
                val xx = x / sc2 + ox; val yy = y / sc2 + oy
                val w1 = noise(xx, yy, 103) - 0.5f; val w2 = noise(xx + 5.5f, yy + 2.2f, 104) - 0.5f
                o[0] = x + 2f * (a * f1 + a2 * w1); o[1] = y + 2f * (a * f2 + a2 * w2)
                o[3] = milk * amt + 0.05f * amt * f1
            }
        },
        clip = false,
    )
    fx(
        EffectType.REEDED_SLIDE, "Reeded glass slide", D, "Vertical glass flutes slide across, each one bending the view behind it.",
        listOf(amount(def = 0.6f), size("Flute width", 0.3f), speed("Slides", 0, 6, 1),
            ch("profile", "Flutes", 0, "Round", "Flat prisms"), warpTurn("Angle"), warpShade()),
        warpT {
            val fw = ((0.04f + p("size") * 0.3f) * u).coerceAtLeast(3f); val sh = sp * t; val flat = i("profile") == 1
            WarpFn { x, y, o ->
                val uu = fr((x - bounds.left) / fw + sh) * 2f - 1f
                o[0] = x - amt * 0.7f * fw * (if (flat) uu else sin(PIF * 0.5f * uu))
                o[3] = amt * (0.06f - 0.16f * uu * uu + 0.05f * uu)
            }
        },
        clip = false,
    )
    fx(
        EffectType.PEBBLED_GLASS, "Pebbled glass", D, "Irregular round bumps of glass magnify the scene, with a small highlight on each.",
        listOf(amount(def = 0.6f), size("Pebble size", 0.35f), speed("Sway", 0, 4, 1), seed(),
            f("fill", "Pebble fullness", 0.4f, 1.6f, 1f, TrackHint.WIDTH, "×%.2f"), warpShade(), f("order", "In neat rows", 0f, 1f, 0f)),
        warpT {
            val cs = ((0.06f + p("size") * 0.4f) * rad).coerceAtLeast(3f); val k = amt * 0.7f; val fill = p("fill"); val order = p("order")
            val shx = 0.35f * cs * cos(TAU * sp * t); val shy = 0.35f * cs * sin(TAU * sp * t)
            WarpFn { x, y, o ->
                val gx = (x + shx) / cs; val gy = (y + shy) / cs
                val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
                var best = 9f; var vx = 0f; var vy = 0f; var br = 1f
                for (j in -1..1) for (i in -1..1) {
                    val ax = ix + i; val ay = iy + j
                    val qx = gx - (ax + lerp(0.2f + 0.6f * hash(ax, ay, 111), 0.5f, order)); val qy = gy - (ay + lerp(0.2f + 0.6f * hash(ax, ay, 112), 0.5f, order))
                    val pr = lerp(0.45f + 0.2f * hash(ax, ay, 113), 0.5f, order) * fill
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
        EffectType.CATHEDRAL_WARP, "Frosted cathedral warp", D, "Old textured church glass: large rounded lumps bend the view over a fine frosted grain.",
        listOf(amount(def = 0.6f), size("Lump size", 0.6f), speed("Shift", 0, 4, 0), seed(),
            f("grain", "Frosted grain", 0f, 8f, 1f, TrackHint.NOISE, "×%.2f"), warpShade()),
        warpT {
            val sc = ((0.2f + p("size") * 0.9f) * rad).coerceAtLeast(4f); val a = amt * 0.1f * rad
            val st = (sc * 0.08f).coerceAtLeast(1f); val at = amt * 0.012f * rad * p("grain")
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
        EffectType.SPINNING_STRIPS, "Spinning strips", D, "Each vertical strip turns around its own axis like a rotating sign, in a wave.",
        listOf(amount("Depth", 0.6f), n("strips", "Strips", 2, 24, 8, TrackHint.PLAIN), speed("Turns", 1, 4, 1), f("stagger", "Wave", 0f, 1f, 0.5f),
            ch("order", "Order", 0, "Across", "From the middle out", "Every other one"), warpTurn("Angle"), warpShade()),
        warpT {
            val ns = i("strips").coerceAtLeast(1); val sw = bounds.width().coerceAtLeast(1f) / ns
            val stg = p("stagger"); val hw = sw * 0.5f; val order = i("order")
            WarpFn { x, y, o ->
                val si = floor((x - bounds.left) / sw)
                val sc = bounds.left + (si + 0.5f) * sw
                val late = when (order) { 1 -> stg * abs(2f * si + 1f - ns) / ns; 2 -> stg * (si.toInt() and 1); else -> stg * si / ns }
                val ph = TAU * (sp * t - late)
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
