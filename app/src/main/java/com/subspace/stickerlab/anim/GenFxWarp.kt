package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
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
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/** An angle (radians) folded onto the front half of a turn (−π/2..π/2), mirrored behind. */
private fun frontAngle(a: Float): Float {
    var v = a % TAU
    if (v > PIF) v -= TAU
    if (v < -PIF) v += TAU
    return if (abs(v) > PIF / 2f) sign(v) * (PIF - abs(v)) else v
}

/** Distort effects of the fourth set: every pixel taken from another place. */
internal fun GenReg.distortFx() {
    val D = ModGroup.DISTORT
    fx(
        ModType.PINCH_PULSE, "Pinch / bulge pulse", D, "Bulges out and pinches in around the anchor (− = pinch first).",
        listOf(f("amount", "Bulge (− pinch)", -1f, 1f, 0.5f, TrackHint.WIDTH), f("radius", "Radius", 0.1f, 1.5f, 0.8f, TrackHint.WIDTH), speed("Pulses", 0, 8, 2)),
        warp {
            val rr = max(2f, p("radius") * rad); val k = amt * (if (sp == 0) 1f else sin(TAU * sp * t)) * 0.85f
            if (abs(k) < 0.01f) null else WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
                if (r < rr && r > 0.01f) { val sr = rr * (r / rr).pow(1f + k); o[0] = cx + dx * sr / r; o[1] = cy + dy * sr / r }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.VORTEX_RINGS, "Vortex rings", D, "Rings twisting one way and the other around the anchor.",
        listOf(f("amount", "Twist", 0f, 180f, 40f, TrackHint.ANGLE, "%.0f°"), f("rings", "Ring width", 0.05f, 1f, 0.3f, TrackHint.WIDTH), speed("Swings", 0, 8, 1)),
        warp {
            val rw = p("rings") * rad; val rr = rad * 1.3f
            val k = Math.toRadians(amt.toDouble()).toFloat() * (if (sp == 0) 1f else sin(TAU * sp * t))
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
                if (r < rr) {
                    val th = -k * sin(TAU * r / rw) * (1f - r / rr)
                    val ca = cos(th); val sa = sin(th)
                    o[0] = cx + dx * ca - dy * sa; o[1] = cy + dx * sa + dy * ca
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.JELLO, "Jello wobble", D, "Wobbles like jelly from a fixed bottom: the top lags behind.",
        listOf(amount("Wobble", 0.5f), speed("Wobbles", 1, 8, 2)),
        warp {
            val bb = bounds.bottom; val bh = bounds.height().coerceAtLeast(1f)
            WarpFn { x, y, o ->
                val k = ((bb - y) / bh).coerceIn(0f, 1.5f)
                o[0] = x - amt * 0.12f * u * k * sin(TAU * sp * t - k * 2f)
                o[1] = bb - (bb - y) / (1f + amt * 0.05f * sin(TAU * 2 * sp * t))
            }
        },
        clip = false,
    )
    fx(
        ModType.SQUASH_WAVE, "Squash wave", D, "Bulges travel up through the element, squeezing it in and out.",
        listOf(amount(def = 0.4f), n("waves", "Waves", 1, 4, 1, TrackHint.PLAIN), speed("Passes", -6, 6, 1)),
        warp {
            val top = bounds.top; val bh = bounds.height().coerceAtLeast(1f); val wv = i("waves")
            WarpFn { x, y, o -> val sx = 1f + amt * 0.35f * sin(TAU * ((y - top) / bh * wv + sp * t)); o[0] = cx + (x - cx) / sx }
        },
        clip = false,
    )
    fx(
        ModType.SHOCKWAVE, "Shockwave", D, "A ring of force bursting out from the anchor.",
        listOf(amount(def = 0.6f), f("width", "Ring width", 0f, 1f, 0.3f, TrackHint.WIDTH), speed("Waves", 1, 8, 1)),
        warp {
            val q = fr(sp * t); val rr = q * rad * 2.2f; val wp = (0.02f + p("width") * 0.15f) * u
            val a0 = amt * 0.06f * u * (1f - q)
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
                if (r > 0.01f) {
                    val e = exp(-((r - rr) / wp).let { it * it })
                    val d = a0 * e
                    o[0] = cx + dx * (r - d) / r; o[1] = cy + dy * (r - d) / r; o[3] = 0.25f * e * (1f - q) * amt
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.TAFFY, "Taffy stretch", D, "Pulled apart sideways like taffy, thinning in the middle.",
        listOf(amount(def = 0.5f), speed("Pulls", 1, 8, 1)),
        warp {
            val k = amt * pulse(); val s = 1f + k * 0.6f; val hw = (bounds.width() * 0.35f).coerceAtLeast(1f)
            WarpFn { x, y, o ->
                o[0] = cx + (x - cx) / s
                o[1] = cy + (y - cy) * (1f + k * 0.6f * exp(-((x - cx) / hw).let { it * it }))
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.MAGNIFIER, "Magnifier", D, "A magnifying glass gliding over the element.",
        listOf(f("zoom", "Zoom", 1.1f, 3f, 1.8f, TrackHint.WIDTH), size("Lens size", 0.35f), speed("Loops", 1, 4, 1)),
        warp {
            val lcx = cx + bounds.width() * 0.3f * sin(TAU * sp * t); val lcy = cy + bounds.height() * 0.25f * sin(TAU * 2 * sp * t)
            val rr = (0.1f + p("size") * 0.8f) * rad; val z = p("zoom")
            WarpFn { x, y, o ->
                val dx = x - lcx; val dy = y - lcy; val r = sqrt(dx * dx + dy * dy)
                if (r < rr * 1.06f) {
                    if (r < rr) { o[0] = lcx + dx / z; o[1] = lcy + dy / z; o[3] = if (dx + dy < -rr * 0.9f) 0.25f else 0f } else o[3] = -0.6f
                }
            }
        },
        clip = false,
    )
    fx(
        ModType.GLASS_BLOCKS, "Glass blocks", D, "Seen through a wall of glass blocks (Wobbles: the glass ripples).",
        listOf(size("Block size", 0.3f), amount(def = 0.5f), speed("Wobbles", 0, 8, 0)),
        warp {
            val s = (0.03f + p("size") * 0.2f) * u
            WarpFn { x, y, o ->
                val ix = floor(x / s); val iy = floor(y / s)
                val lx = x / s - ix - 0.5f; val ly = y / s - iy - 0.5f
                val wob = if (sp == 0) 0f else 0.08f * s * sin(TAU * (sp * t + hash(ix.toInt(), iy.toInt())))
                o[0] = (ix + 0.5f) * s + lx * s * (1f - amt * 0.6f) + wob
                o[1] = (iy + 0.5f) * s + ly * s * (1f - amt * 0.6f) - wob
                o[3] = -0.18f * amt * (abs(lx) + abs(ly)) + 0.1f * amt * (-lx - ly)
            }
        },
        clip = false,
    )
    fx(
        ModType.RIBBED_GLASS, "Ribbed glass", D, "Seen through ribbed (fluted) glass (Slides: the ribs move).",
        listOf(f("rib", "Rib width", 0f, 1f, 0.25f, TrackHint.WIDTH), amount(def = 0.6f), ch("dir", "Ribs", 0, "Upright", "Lying"), speed("Slides", -4, 4, 0)),
        warp {
            val rp = (0.01f + p("rib") * 0.08f) * u; val vert = i("dir") == 0
            WarpFn { x, y, o ->
                val v = if (vert) x else y
                val ph = TAU * (v / rp - sp * t)
                val d = amt * rp * 0.6f * sin(ph)
                if (vert) o[0] = x + d else o[1] = y + d
                o[3] = 0.12f * amt * cos(ph)
            }
        },
        clip = false,
    )
    fx(
        ModType.FUNHOUSE, "Funhouse mirror", D, "A curved mirror: stretched tall at one end, squat at the other, swapping back and forth.",
        listOf(amount(def = 0.5f), speed("Swaps", 0, 8, 1)),
        warp {
            val top = bounds.top; val bh = bounds.height().coerceAtLeast(1f)
            val k = if (sp == 0) 1f else sin(TAU * sp * t)
            val g = 1f + amt * 0.8f * k
            WarpFn { x, y, o ->
                val rel = (y - top) / bh
                val sx = 1f + amt * 0.6f * (0.5f - rel.coerceIn(0f, 1f)) * k
                o[0] = cx + (x - cx) / sx
                if (rel in 0f..1f) o[1] = top + bh * rel.pow(max(0.2f, g))
            }
        },
        clip = false,
    )
    fx(
        ModType.SPHERE_SPIN, "Sphere spin", D, "Wrapped around a ball that turns.",
        listOf(size("Ball size", 0.5f), speed("Turns", -4, 4, 1), amount("Shading", 0.5f)),
        warp {
            val rr = min(bounds.width(), bounds.height()) * 0.5f * (0.6f + p("size") * 0.8f)
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r2 = dx * dx + dy * dy
                if (r2 >= rr * rr) { o[2] = 0f; return@WarpFn }
                val zz = sqrt(rr * rr - r2)
                val lon = frontAngle(atan2(dx, zz) + TAU * sp * t)
                val lat = asin((dy / rr).coerceIn(-1f, 1f))
                o[0] = cx + rr * lon / (PIF / 2f); o[1] = cy + rr * lat / (PIF / 2f)
                o[3] = -(1f - zz / rr) * 0.6f * amt + (if (dx + dy < -rr * 0.6f && r2 > rr * rr * 0.2f) 0.15f * amt else 0f)
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.CYLINDER_SPIN, "Cylinder spin", D, "Wrapped around an upright drum that turns.",
        listOf(size("Drum width", 0.5f), speed("Turns", -4, 4, 1), amount("Shading", 0.5f)),
        warp {
            val rr = bounds.width() * 0.5f * (0.7f + p("size") * 0.6f)
            WarpFn { x, _, o ->
                val dx = x - cx
                if (abs(dx) >= rr) { o[2] = 0f; return@WarpFn }
                val th = frontAngle(asin(dx / rr) + TAU * sp * t)
                o[0] = cx + rr * th / (PIF / 2f)
                o[3] = -(1f - cos(asin(dx / rr))) * 0.6f * amt
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.WAVING_FLAG, "Waving flag", D, "Waves like a flag on a pole at the left, with shading in the folds.",
        listOf(amount(def = 0.5f), n("waves", "Waves", 1, 4, 2, TrackHint.PLAIN), speed("Speed", -6, 6, 2)),
        warp {
            val left = bounds.left; val bw = bounds.width().coerceAtLeast(1f); val wv = i("waves")
            WarpFn { x, y, o ->
                val k = ((x - left) / bw).coerceIn(0f, 1.2f)
                val ph = TAU * (k * wv - sp * t)
                o[1] = y - amt * 0.06f * u * sin(ph) * k
                o[0] = x - amt * 0.01f * u * cos(ph) * k
                o[3] = 0.2f * amt * cos(ph) * k
            }
        },
        clip = false,
    )
    fx(
        ModType.LIQUID_WOBBLE, "Liquid wobble", D, "Big, slow, liquid wobbles all over.",
        listOf(amount(def = 0.5f), size("Wobble size", 0.4f), speed("Wobbles", 1, 4, 1)),
        warp {
            val sc = (0.1f + p("size") * 0.5f) * u; val a0 = amt * 0.05f * u
            WarpFn { x, y, o ->
                o[0] = x + a0 * (loopNoise(x / sc, y / sc, sp) - 0.5f) * 2f
                o[1] = y + a0 * (loopNoise(x / sc, y / sc, sp, 1.5f, 7) - 0.5f) * 2f
            }
        },
        clip = false,
    )
    fx(
        ModType.STRETCH_SMEAR, "Stretch smear", D, "Everything past a moving line is smeared out from it.",
        listOf(ch("dir", "Smear", 0, "Down", "Up", "Left", "Right"), amount("Line travel", 0.6f), speed("Sweeps", 1, 8, 1)),
        warp {
            val d = i("dir"); val k = 0.5f + 0.45f * amt * sin(TAU * sp * t)
            val ly = bounds.top + bounds.height() * (if (d == 1) 1f - k else k)
            val lx = bounds.left + bounds.width() * (if (d == 2) 1f - k else k)
            WarpFn { x, y, o ->
                when (d) {
                    0 -> if (y > ly) o[1] = ly
                    1 -> if (y < ly) o[1] = ly
                    2 -> if (x < lx) o[0] = lx
                    else -> if (x > lx) o[0] = lx
                }
            }
        },
        clip = false,
    )
    fx(
        ModType.SLICE_SHIFT, "Slice shift", D, "Horizontal slices sliding back and forth against each other.",
        listOf(n("slices", "Slices", 2, 24, 8, TrackHint.PLAIN), amount(def = 0.4f), speed("Slides", 1, 8, 1)),
        warp {
            val sl = i("slices"); val sh = bounds.height() / sl; val top = bounds.top
            WarpFn { x, y, o ->
                val k = floor((y - top) / sh).toInt()
                o[0] = x - amt * 0.12f * u * sin(TAU * (sp * t + k * 0.37f)) * (if (k % 2 == 0) 1f else -1f)
            }
        },
        clip = false,
    )
    fx(
        ModType.BUBBLE_LENSES, "Bubble lenses", D, "A grid of little lenses swelling one after another.",
        listOf(size("Lens size", 0.3f), amount(def = 0.6f), speed("Swells", 0, 8, 1)),
        warp {
            val s = (0.04f + p("size") * 0.2f) * u
            WarpFn { x, y, o ->
                val ix = floor(x / s); val iy = floor(y / s)
                val ccx = (ix + 0.5f) * s; val ccy = (iy + 0.5f) * s
                val dx = x - ccx; val dy = y - ccy; val r = sqrt(dx * dx + dy * dy); val rr = s * 0.48f
                if (r < rr && r > 0.01f) {
                    val k = amt * (if (sp == 0) 1f else 0.5f + 0.5f * sin(TAU * (sp * t + hash(ix.toInt(), iy.toInt()))))
                    val sr = rr * (r / rr).pow(1f + k)
                    o[0] = ccx + dx * sr / r; o[1] = ccy + dy * sr / r
                    o[3] = if (r > rr * 0.9f) -0.25f * k else 0.1f * k * (1f - r / rr)
                }
            }
        },
        clip = false,
    )
    fx(
        ModType.SPIRAL_WARP, "Spiral warp", D, "Twisted into an endless spiral around the anchor (Turns: it spins).",
        listOf(f("amount", "Twist (− = other way)", -1f, 1f, 0.4f, TrackHint.ANGLE), speed("Turns", -4, 4, 0)),
        warp {
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = max(sqrt(dx * dx + dy * dy), rad * 0.05f)
                val th = -(amt * PIF * ln(r / rad) + TAU * sp * t)
                val ca = cos(th); val sa = sin(th)
                o[0] = cx + dx * ca - dy * sa; o[1] = cy + dx * sa + dy * ca
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.WIND_BLOW, "Wind blow", D, "Bent by gusts of wind, more at the top (− = blows the other way).",
        listOf(f("amount", "Wind (− = left)", -1f, 1f, 0.5f, TrackHint.WIDTH), speed("Gusts", 1, 8, 2)),
        warp {
            val bb = bounds.bottom; val bh = bounds.height().coerceAtLeast(1f)
            val gust = 0.6f + 0.4f * sin(TAU * sp * t)
            WarpFn { x, y, o ->
                val k = ((bb - y) / bh).coerceIn(0f, 1.3f).pow(1.5f)
                val flutter = 0.15f * sin(TAU * (y / (0.05f * u) + 3 * sp * t))
                o[0] = x - amt * 0.12f * u * k * (gust + flutter * k)
            }
        },
        clip = false,
    )
    fx(
        ModType.QUAKE_SPLIT, "Quake split", D, "Cracks down the middle and the halves shake apart.",
        listOf(amount(def = 0.5f), f("jag", "Jagged crack", 0f, 1f, 0.6f, TrackHint.NOISE), speed("Quakes", 1, 8, 2)),
        warp {
            val jag = p("jag"); val off = amt * 0.035f * u * abs(sin(PIF * fr(sp * t))).pow(0.5f)
            WarpFn { x, y, o ->
                val crack = cx + bounds.width() * 0.12f * jag * (noise(y / (0.06f * u), 0.5f) - 0.5f) * 2f
                val side = if (x < crack) -1f else 1f
                o[0] = x - side * off; o[1] = y + side * off * 0.6f
                if (abs(x - crack) < off * 1.2f) o[3] = -0.7f
            }
        },
        clip = false,
    )
    fx(
        ModType.CRACKED_GLASS, "Cracked glass", D, "Seen through cracked glass: shards slightly out of line.",
        listOf(size("Shard size", 0.4f), amount(def = 0.5f), speed("Wobbles", 0, 8, 0), seed()),
        warp {
            val s = (0.05f + p("size") * 0.3f) * u
            WarpFn { x, y, o ->
                val v = vor(x, y, s)
                val id = (v[2] * 1e6f).toInt(); val edge = v[1]
                val wob = if (sp == 0) 1f else 0.6f + 0.4f * sin(TAU * (sp * t + v[2]))
                val k = amt * 0.025f * u * wob
                o[0] = x + (hash(id, 1) - 0.5f) * k; o[1] = y + (hash(id, 2) - 0.5f) * k
                o[3] = (hash(id, 3) - 0.5f) * 0.2f * amt + (if (edge < 0.025f) 0.5f * amt else 0f)
            }
        },
        clip = false,
    )
    fx(
        ModType.LINE_BOIL, "Line boil", D, "Hand-drawn jitter: the picture wiggles a little on every drawing.",
        listOf(amount(def = 0.5f), size("Wiggle size", 0.3f), speed("Drawings / loop", 1, 24, 8)),
        warp {
            val sc = (0.01f + p("size") * 0.06f) * u; val a0 = amt * 0.006f * u; val st = step(n)
            WarpFn { x, y, o ->
                o[0] = x + a0 * (noise(x / sc, y / sc, st * 31) - 0.5f) * 2f
                o[1] = y + a0 * (noise(x / sc, y / sc, st * 31 + 7) - 0.5f) * 2f
            }
        },
        clip = false,
    )
    fx(
        ModType.TILE_SHUFFLE, "Tile shuffle", D, "Cut into tiles that swap places, like a sliding puzzle gone wild.",
        listOf(n("tiles", "Tiles per side", 2, 10, 4, TrackHint.PLAIN), amount("Chance", 0.5f), speed("Shuffles / loop", 1, 12, 4), seed()),
        warp {
            val nt = i("tiles").coerceAtLeast(2); val tw = bounds.width() / nt; val th = bounds.height() / nt; val st = step(n)
            val bl = bounds.left; val bt = bounds.top
            WarpFn { x, y, o ->
                val ix = floor((x - bl) / tw).toInt(); val iy = floor((y - bt) / th).toInt()
                if (ix !in 0 until nt || iy !in 0 until nt) return@WarpFn
                val k = iy * nt + ix
                if (hash(k, st) < amt) {
                    val j = (hash(k, st, 2) * nt * nt).toInt().coerceIn(0, nt * nt - 1)
                    o[0] = x - ix * tw + (j % nt) * tw; o[1] = y - iy * th + (j / nt) * th
                }
            }
        },
        clip = false,
    )
    fx(
        ModType.RING_ROTATE, "Ring rotate", D, "Cut into rings that turn, every other one the other way.",
        listOf(n("rings", "Rings", 2, 12, 5, TrackHint.PLAIN), f("radius", "Radius", 0.2f, 2f, 1.1f, TrackHint.WIDTH), speed("Turns", -4, 4, 1), b("alt", "Alternate directions", true)),
        warp {
            val rr = p("radius") * rad; val nr = i("rings").coerceAtLeast(2); val alt = p("alt") > 0.5f
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
                if (r < rr) {
                    val k = (r / rr * nr).toInt()
                    val th = -TAU * sp * t * (if (alt && k % 2 == 1) -1f else 1f)
                    val ca = cos(th); val sa = sin(th)
                    o[0] = cx + dx * ca - dy * sa; o[1] = cy + dx * sa + dy * ca
                }
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.BLOCK_GLITCH, "Block glitch", D, "Random blocks of the picture jump out of place.",
        listOf(amount(def = 0.5f), n("blocks", "Blocks", 1, 16, 6, TrackHint.PLAIN), speed("Glitches / loop", 1, 24, 8), seed()),
        warp {
            val st = step(n); if (hash(st, 99) < 0.25f) return@warp null
            val nb = i("blocks"); val bw = bounds.width(); val bh = bounds.height()
            val rx = FloatArray(nb) { bounds.left + hash(st, it, 1) * bw }; val ry = FloatArray(nb) { bounds.top + hash(st, it, 2) * bh }
            val rw = FloatArray(nb) { (0.1f + 0.4f * hash(st, it, 3)) * bw }; val rh = FloatArray(nb) { (0.03f + 0.15f * hash(st, it, 4)) * bh }
            val ox = FloatArray(nb) { (hash(st, it, 5) - 0.5f) * amt * 0.4f * bw }; val oy = FloatArray(nb) { (hash(st, it, 6) - 0.5f) * amt * 0.05f * bh }
            WarpFn { x, y, o ->
                for (k in 0 until nb) if (x >= rx[k] && x < rx[k] + rw[k] && y >= ry[k] && y < ry[k] + rh[k]) {
                    o[0] = x + ox[k]; o[1] = y + oy[k]; o[3] = if (k % 2 == 0) 0.1f else -0.1f
                    break
                }
            }
        },
        clip = false,
    )
    fx(
        ModType.V_ROLL, "Vertical roll", D, "The picture rolls through like a TV losing its vertical hold.",
        listOf(f("amount", "Black bar", 0f, 1f, 0.4f, TrackHint.HEIGHT), speed("Rolls", -4, 4, 1)),
        warp {
            val top = bounds.top; val bh = bounds.height().coerceAtLeast(1f); val bar = amt * 0.06f
            WarpFn { x, y, o ->
                if (y < top || y > bounds.bottom) return@WarpFn
                val q = fr((y - top) / bh + sp * t)
                o[1] = top + q * bh
                if (q < bar || q > 1f - bar * 0.3f) o[3] = -1f
            }
        },
        clip = false,
    )
}

/** Draws the layer moved by [m] (camera moves). */
private fun Gx.moved(c: Canvas, p: Paint, m: Matrix, alpha: Float = 1f) {
    p.reset(); p.isFilterBitmap = true; p.isAntiAlias = true
    p.alpha = (alpha.coerceIn(0f, 1f) * 255).toInt()
    ctx.layer.draw(c, m, p)
}

/** Camera effects of the fourth set: the whole layer moved like a camera would. */
internal fun GenReg.cameraFx() {
    val K = ModGroup.CAMERA
    fx(
        ModType.HANDHELD, "Handheld", K, "The gentle drift and sway of a camera held by hand.",
        listOf(amount(def = 0.5f), speed("Detail", 1, 4, 1)),
        draw { c, p ->
            val m = Matrix()
            m.postRotate(amt * 1.5f * tnoise(n, 0.71f), cx, cy)
            m.postTranslate(amt * 0.015f * u * tnoise(n, 0.1f), amt * 0.012f * u * tnoise(n, 0.37f))
            moved(c, p, m); true
        },
        anchor = "Turn center", clip = false,
    )
    fx(
        ModType.DOLLY_ZOOM, "Dolly zoom", K, "The vertigo shot: the middle stays, the edges rush in and out.",
        listOf(amount(def = 0.5f), speed("Zooms", 1, 4, 1)),
        warp {
            val k = amt * 0.5f * sin(TAU * sp * t)
            WarpFn { x, y, o ->
                val dx = x - cx; val dy = y - cy; val r = sqrt(dx * dx + dy * dy)
                val s = 1f + k * (r / rad).pow(1.5f)
                o[0] = cx + dx / s; o[1] = cy + dy / s
            }
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.WHIP_PAN, "Whip pan", K, "A fast blurred swish out of the frame and back in from the other side.",
        listOf(amount("Distance", 0.6f), ang("angle", "Direction", 0f), speed("Whips", 1, 4, 1), f("hold", "Still time", 0f, 0.9f, 0.6f, TrackHint.WIDTH)),
        draw { c, p ->
            val q = fr(n * t); val hd = p("hold").coerceIn(0f, 0.9f)
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val dist = amt * 1.5f * u
            fun off(v: Float): Float { if (v < hd) return 0f; val k = (v - hd) / (1f - hd); return if (k < 0.5f) sm(0f, 0.5f, k) else sm(0.5f, 1f, k) - 1f }
            val o0 = off(q)
            val moving = q >= hd
            if (!moving) { moved(c, p, Matrix()); return@draw true }
            val copies = 8
            for (k in 0 until copies) {
                val oo = off((q - k * 0.006f).coerceAtLeast(0f)).let { if (abs(it - o0) > 0.5f) o0 else it }
                val m = Matrix(); m.postTranslate(ca * dist * oo, sa * dist * oo)
                moved(c, p, m, 1.6f / copies)
            }
            true
        },
        clip = false,
    )
    fx(
        ModType.CRASH_ZOOM, "Crash zoom", K, "Zooms in with sudden jolts, step by step, then starts over.",
        listOf(amount(def = 0.5f), n("steps", "Steps", 2, 5, 3, TrackHint.PLAIN), speed("Times / loop", 1, 4, 1)),
        draw { c, p ->
            val st = i("steps").coerceAtLeast(2); val f0 = fr(n * t) * st
            val k = floor(f0); val q = f0 - k
            val s = 1f + amt * 0.5f * k / (st - 1)
            val m = Matrix(); m.postScale(s, s, cx, cy)
            if (q < 0.15f) m.postTranslate(amt * 0.012f * u * sin(TAU * q * 20f), amt * 0.008f * u * cos(TAU * q * 17f))
            moved(c, p, m); true
        },
        anchor = "Zoom center", clip = false,
    )
    fx(
        ModType.BARREL_ROLL, "Barrel roll", K, "A full roll of the camera with a little dip, then a rest.",
        listOf(amount("Dip", 0.4f), speed("Rolls (±)", -4, 4, 1), f("hold", "Rest", 0f, 0.9f, 0.4f, TrackHint.WIDTH)),
        draw { c, p ->
            val q = fr(n * t); val hd = p("hold").coerceIn(0f, 0.9f)
            val e = if (q < hd) 0f else sm(hd, 1f, q)
            val m = Matrix()
            m.postRotate(360f * e * (if (sp < 0) -1f else 1f), cx, cy)
            val s = 1f - amt * 0.25f * sin(PIF * e); m.postScale(s, s, cx, cy)
            moved(c, p, m); true
        },
        anchor = "Turn center", clip = false,
    )
    fx(
        ModType.SURVEILLANCE_PAN, "Surveillance pan", K, "Pans slowly side to side, pausing at each end like a security camera.",
        listOf(amount("Pan", 0.5f), speed("Pans", 1, 4, 1), f("hold", "Pause", 0f, 0.8f, 0.3f, TrackHint.WIDTH)),
        draw { c, p ->
            val q = fr(n * t) * 2f; val half = floor(q); val k = q - half; val hd = p("hold") * 0.5f
            val e = sm(hd, 1f - hd, k)
            val pos = if (half < 1f) -1f + 2f * e else 1f - 2f * e
            val m = Matrix(); m.postTranslate(amt * 0.15f * u * pos, 0f)
            moved(c, p, m); true
        },
        clip = false,
    )
    fx(
        ModType.DUTCH_SWING, "Dutch tilt swing", K, "The camera tilts one way and the other.",
        listOf(f("amount", "Tilt", 0f, 30f, 12f, TrackHint.ANGLE, "%.0f°"), speed("Swings", 1, 8, 1)),
        draw { c, p -> val m = Matrix(); m.postRotate(amt * sin(TAU * sp * t), cx, cy); moved(c, p, m); true },
        anchor = "Turn center", clip = false,
    )
    fx(
        ModType.SPIN_ZOOM, "Spin zoom", K, "Spins around while zooming in and back out.",
        listOf(amount("Zoom", 0.5f), speed("Spins (±)", -4, 4, 1)),
        draw { c, p ->
            val m = Matrix()
            m.postRotate(360f * sp * t, cx, cy)
            val s = 1f + amt * 0.6f * sin(PIF * fr(n * t)); m.postScale(s, s, cx, cy)
            moved(c, p, m); true
        },
        anchor = "Center", clip = false,
    )
    fx(
        ModType.STUTTER, "Stutter (low fps)", K, "Plays the element's motion in a few choppy poses (draws the bare element: effects above this one are left out).",
        listOf(n("speed", "Poses / loop", 2, 24, 6, TrackHint.SPEED)),
        draw { c, p ->
            val db = ctx.drawBase ?: return@draw false
            val fps = n.coerceAtLeast(2)
            p.reset(); p.isFilterBitmap = true; p.isAntiAlias = true
            db(floor(t * fps) / fps, c, p); true
        },
        clip = false,
    )
    fx(
        ModType.WALKING_CAM, "Walking cam", K, "The bob and sway of a camera carried while walking.",
        listOf(amount(def = 0.5f), speed("Steps (pairs)", 1, 8, 2)),
        draw { c, p ->
            val m = Matrix()
            m.postRotate(amt * 1.5f * sin(TAU * sp * t), cx, cy)
            m.postTranslate(amt * 0.006f * u * sin(TAU * sp * t), -amt * 0.02f * u * abs(sin(TAU * sp * t)))
            moved(c, p, m); true
        },
        anchor = "Turn center", clip = false,
    )
}
