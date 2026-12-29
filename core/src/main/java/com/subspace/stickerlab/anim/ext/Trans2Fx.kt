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

/**
 * Second set of reveal transitions (material and digital reveals). All are masks: 0 hidden .. 1 shown.
 * GPU ports: `GpuMasksExt2.kt` (keep both in step).
 */

/** 0 outside, 1 inside; [d] = signed distance in px (positive inside), [s] = soft width. */
private fun Gx.tEdge(d: Float, s: Float) = sm(-s, s, d)

/** Distance from the anchor to the farthest corner of the bounds. */
fun Gx.t2Far(): Float {
    val ax = max(abs(bounds.left - cx), abs(bounds.right - cx)); val ay = max(abs(bounds.top - cy), abs(bounds.bottom - cy))
    return max(sqrt(ax * ax + ay * ay), 1f)
}

/** Half the extent of the bounds along the direction (ca, sa), plus 1 px. */
fun Gx.t2Ext(ca: Float, sa: Float) = (bounds.width() * abs(ca) + bounds.height() * abs(sa)) * 0.5f + 1f

/** How far along a place is (0 first .. 1 last) that is [dn] from the middle, growing from the center, the edges or all over. */
private fun grown(from: Int, dn: Float) = when (from) { 0 -> dn; 1 -> 1f - dn; else -> 0.5f }

fun GenReg.trans2Fx() {
    val T = EffectGroup.TRANSITION

    // 21 ---------------------------------------------------------------
    fx(
        EffectType.INK_DROPS_REVEAL, "Ink drops reveal", T, "Ink blots spread and merge to show the element.",
        reveal(n("drops", "Drops", 2, 16, 7, TrackHint.PLAIN), size("Edge wobble", 0.4f), seed(), soft(), f("late", "One after another", 0f, 0.9f, 0.5f), wide(), wayShapes()),
        viewWipe { f, s ->
            val nd = i("drops").coerceIn(1, 16)
            val bw = bounds.width(); val bh = bounds.height()
            val diag = sqrt(bw * bw + bh * bh) * 1.05f
            val wob = p("size") * 0.12f * u * (1f - f)
            val sc = 0.07f * u
            val px = FloatArray(nd); val py = FloatArray(nd); val gr = FloatArray(nd)
            for (k in 0 until nd) {
                px[k] = bounds.left + bw * (0.1f + 0.8f * hash(k, 1)); py[k] = bounds.top + bh * (0.1f + 0.8f * hash(k, 2))
                val dl = hash(k, 3) * p("late")
                gr[k] = cl((f - dl) / (1f - dl)) * diag
            }
            MaskFn { x, y ->
                var best = -1e9f
                for (k in 0 until nd) {
                    val dx = x - px[k]; val dy = y - py[k]
                    best = max(best, gr[k] - sqrt(dx * dx + dy * dy))
                }
                tEdge(best + (noise(x / sc, y / sc, 5) - 0.5f) * 2f * wob, s)
            }
        },
    )

    // 22 ---------------------------------------------------------------
    fx(
        EffectType.COFFEE_STAIN_REVEAL, "Coffee stain reveal", T, "Stain rings creep outward and fill.",
        reveal(size("Ring width", 0.35f), f("wobble", "Wobble", 0f, 1f, 0.5f, TrackHint.PLAIN), seed(), soft(), n("rings", "Stain rings", 1, 6, 2, TrackHint.PLAIN), wide(), wayAround()),
        viewWipe { f, s ->
            val rw = (0.01f + p("size") * 0.05f) * u
            val wb = p("wobble") * 0.25f * rad
            val sc = 0.6f * rad
            val reach = t2Far() * 1.1f + wb + rw
            val ro = f * reach; val nr = i("rings")
            val ri = cl((f - 0.3f) / 0.7f) * reach
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val dw = sqrt(dx * dx + dy * dy) + (fbm(dx / sc, dy / sc, 3) - 0.5f) * 2f * wb
                val ring = tEdge(rw - abs(dw - ro), s)
                var best = ring; var at = 1f; var thick = 1f
                for (k in 1 until nr) { at *= 0.62f; thick *= 0.6f; best = max(best, tEdge(rw * thick - abs(dw - ro * at), s)) }
                max(best, tEdge(ri - dw, s))
            }
        },
        anchor = "Center",
    )

    // 23 ---------------------------------------------------------------
    fx(
        EffectType.FROST_GROWTH_REVEAL, "Frost growth reveal", T, "Ice-crystal branches spread over the glass to show the element.",
        reveal(size("Crystal size", 0.4f), seed(), soft(), ch("grow", "Grows from", 0, "The center", "The edges", "All over"), f("fine", "Fine crystals", 0.1f, 1f, 0.35f, TrackHint.WIDTH), wide(), goesOut()),
        viewWipe { f, s ->
            val cs = (0.06f + p("size") * 0.25f) * u
            val far = t2Far(); val grow = i("grow"); val fine = p("fine")
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val dn = grown(grow, cl(sqrt(dx * dx + dy * dy) / far))
                val e1 = vor(dx, dy, cs, 0)[1]
                val e2 = vor(dx, dy, cs * fine, 5)[1]
                val l = min(e1, e2 * 1.4f) // near a crystal line: small
                val a = dn * 0.55f + sm(0f, 0.5f, l) * 0.4f
                tEdge((f * 1.1f - 0.05f - a) * cs * 2f, s)
            }
        },
        anchor = "Center",
    )

    // 24 ---------------------------------------------------------------
    fx(
        EffectType.VINE_GROWTH_REVEAL, "Vine growth reveal", T, "Vines crawl outward, leaving the picture behind them.",
        reveal(n("vines", "Vines", 3, 16, 7, TrackHint.PLAIN), f("curl", "Curl", 0f, 1f, 0.5f, TrackHint.PLAIN), seed(), soft(), f("thick", "Vine thickness", 0.3f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), f("wave", "Curl length", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), wayAround()),
        viewWipe { f, s ->
            val nv = i("vines").coerceAtLeast(1)
            val far = t2Far()
            val wv = 0.025f * u * (0.6f + f) * p("thick")
            val cw = p("curl") * 0.35f
            val wl = 0.12f * rad * p("wave")
            val ff = cl((f - 0.25f) / 0.75f)
            val rf = ff * (far * 1.1f + 0.1f * rad)
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val d = sqrt(dx * dx + dy * dy)
                val a = turnsOf(dy, dx) * nv + sin(d / wl) * cw
                val k = floor(a)
                val kk = ((k.toInt() % nv) + nv) % nv
                val tip = f * (0.75f + 0.25f * hash(kk, 4)) * far * 1.3f
                val lat = abs(fr(a) - 0.5f) / nv * TAU * d
                val vine = min(tEdge(wv - lat, s), tEdge(tip - d, s))
                val fill = tEdge(rf + (noise(dx / wl, dy / wl, 9) - 0.5f) * 0.2f * rad * ff - d, s)
                max(vine, fill)
            }
        },
        anchor = "Center",
    )

    // 25 ---------------------------------------------------------------
    fx(
        EffectType.CRACK_OPEN_REVEAL, "Crack open reveal", T, "Cracks spread then the plates fall away.",
        reveal(size("Plate size", 0.4f), seed(), soft(), ch("grow", "Grows from", 0, "The center", "The edges", "All over"), f("crack", "Crack width", 0f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), goesOut()),
        viewWipe { f, s ->
            val cs = (0.08f + p("size") * 0.3f) * u
            val far = t2Far()
            val cw = 0.6f + 0.012f * u * p("crack"); val grow = i("grow")
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val dn = grown(grow, cl(sqrt(dx * dx + dy * dy) / far))
                val v = vor(dx, dy, cs, 0); val e = v[1]; val id = v[2]
                val crack = min(sm(-0.75f, 0.75f, cw - e * cs * 0.5f), tEdge((f * 2.5f - 0.05f - dn) * rad * 0.5f, s))
                val q = cl((f - 0.4f - id * 0.3f - dn * 0.2f) / 0.1f)
                when {
                    q >= 0.999f -> 1f
                    q <= 0f -> crack
                    else -> max(crack, tEdge(q * cs * 0.8f - e * cs * 0.5f, s))
                }
            }
        },
        anchor = "Center",
    )

    // 26 ---------------------------------------------------------------
    fx(
        EffectType.BURN_EDGE_REVEAL, "Burn edge reveal", T, "A glowing char line eats a blank paper layer away.",
        reveal(ang("angle", "Direction", -90f), size("Raggedness", 0.5f), seed(), soft(), f("patch", "Patch size", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("fine", "Fine tatters", 0f, 1f, 0.15f), goesOut()),
        viewWipe { f, s ->
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val ext = t2Ext(ca, sa)
            val rg = 0.1f + p("size") * 0.35f
            val sc = 0.25f * rad * p("patch"); val fine = p("fine"); val coarse = 0.85f - (fine - 0.15f)
            MaskFn { x, y ->
                val pn = cl(((x - cx) * ca + (y - cy) * sa) / ext * 0.5f + 0.5f)
                val n1 = fbm(x / sc, y / sc, 2)
                val n2 = noise(x / (sc * 0.15f), y / (sc * 0.15f), 11)
                val key = pn * (1f - rg) + (n1 * coarse + n2 * fine) * rg
                tEdge((f * 1.1f - 0.05f - key) * rad * 1.5f, s)
            }
        },
    )

    // 27 ---------------------------------------------------------------
    fx(
        EffectType.WATER_FILL_REVEAL, "Water fill reveal", T, "Water rises with a wavy surface, showing the image under it.",
        reveal(size("Wave height", 0.35f), n("waves", "Waves across", 1, 8, 3, TrackHint.PLAIN), n("slosh", "Slosh / loop", 0, 4, 1, TrackHint.PLAIN), soft(), fromBottom("Rises from"), f("chop", "Choppiness", 0f, 1f, 0.4f), goesOut()),
        viewWipe { f, s ->
            val amp = (0.01f + p("size") * 0.08f) * u
            val wl = bounds.width() / i("waves").coerceAtLeast(1)
            val ph = t * i("slosh"); val chop = p("chop"); val swell = 0.6f - (chop - 0.4f)
            val base = bounds.bottom + amp + s - f * (bounds.height() + 2f * amp + 2f * s)
            MaskFn { x, y ->
                val lx = (x - bounds.left) / wl
                val wave = amp * (sin(TAU * (lx + ph)) * swell + sin(TAU * (lx * 1.7f - ph * 2f) + 1.3f) * chop)
                tEdge(y - base - wave, s)
            }
        },
    )

    // 28 ---------------------------------------------------------------
    fx(
        EffectType.SAND_POUR_REVEAL, "Sand pour reveal", T, "Sand pours down and settles to form the picture.",
        reveal(size("Grain size", 0.3f), f("slope", "Pile slope", 0.2f, 1.5f, 0.6f, TrackHint.PLAIN), seed(), soft(), fromBottom("Piles up from"), f("side", "Pours at (side)", -1f, 1f, 0f), f("stream", "Stream width", 0f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), goesOut()),
        viewWipe { f, s ->
            val gs = (0.004f + p("size") * 0.02f) * u
            val sl = p("slope")
            val px = cx + p("side") * bounds.width() * 0.5f
            val hx = max(px - bounds.left, bounds.right - px)
            val hh = f * (bounds.height() + sl * hx + 4f * gs + 2f * s) - 2f * gs - s
            val sw = 0.03f * u * sm(0f, 0.04f, f) * (1f - sm(0.8f, 0.97f, f)) * p("stream")
            val tip = bounds.top + cl(f / 0.08f) * bounds.height()
            MaskFn { x, y ->
                val surf = bounds.bottom - (hh - sl * abs(x - px))
                val gr = (hash(floor(x / gs).toInt(), floor(y / gs).toInt(), 3) - 0.5f) * gs * 3f
                val pile = tEdge(y - surf + gr, s)
                val stream = if (sw <= 0f) 0f else min(tEdge(sw - abs(x - px) + gr * 0.5f, s), tEdge(tip - y, s))
                max(pile, stream)
            }
        },
    )

    // 29 ---------------------------------------------------------------
    fx(
        EffectType.MOLD_SPREAD_REVEAL, "Mold spread reveal", T, "Fuzzy patches spread to reveal.",
        reveal(size("Patch size", 0.4f), f("fuzz", "Fuzz", 0f, 1f, 0.5f, TrackHint.PLAIN), seed(), soft(), order("All over"), wide(), wayShapes()),
        viewWipe { f, s ->
            val cs = (0.08f + p("size") * 0.3f) * u
            val fz = p("fuzz") * 0.35f
            val fs = cs * 0.08f; val order = i("order")
            MaskFn { x, y ->
                val v = vor(x - cx, y - cy, cs, 0); val f1 = v[0]; val id = if (order == 0) v[2] else startAt(order, x, y) * 0.7f + v[2] * 0.3f
                val r = cl((f - id * 0.55f) / 0.45f) * 1.7f
                val fuzz = (noise(x / fs, y / fs, 4) * 0.6f + noise(x / (fs * 0.4f), y / (fs * 0.4f), 8) * 0.4f - 0.5f) * 2f * fz
                tEdge((r * (1f + fuzz) - f1) * cs, s)
            }
        },
    )

    // 30 ---------------------------------------------------------------
    fx(
        EffectType.SMOKE_CLEAR_REVEAL, "Smoke clear reveal", T, "A cloud of smoke drifts off to uncover the image.",
        reveal(size("Smoke scale", 0.5f), ang("angle", "Drift direction", 0f), seed(), soft(0.5f), f("rise", "Rises", -2f, 3f, 1f), wide("Stretch"), goesOut()),
        viewWipe { f, _ ->
            val sc = (0.15f + p("size") * 0.6f) * rad
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val ox = ca * f * 2.5f; val oy = sa * f * 2.5f - f * p("rise")
            val w = 0.03f + p("soft") * 0.2f
            val thr = f * (1.2f + 2f * w) - w
            MaskFn { x, y ->
                val dn = fbm(x / sc - ox, y / sc - oy, 6) * 0.8f + noise(x / (sc * 0.3f) - ox * 2f, y / (sc * 0.3f) - oy * 2f, 12) * 0.2f
                sm(-w, w, thr - dn)
            }
        },
    )

    // 31 ---------------------------------------------------------------
    fx(
        EffectType.CLOUD_PART_REVEAL, "Cloud part reveal", T, "Two cloud banks open to show the element.",
        reveal(ch("dir", "Opening", 0, "Sideways", "Up and down"), size("Puff size", 0.4f), seed(), soft(), turned("Tilt"), wayAround()),
        viewWipe { f, s ->
            val vert = i("dir") == 1
            val ps = (0.05f + p("size") * 0.2f) * u
            val amp = ps * 0.8f
            val half = if (p("turn") != 0f) t2Far() else if (vert) max(cy - bounds.top, bounds.bottom - cy) else max(cx - bounds.left, bounds.right - cx)
            val gap = -amp - s + f * (half + 2f * amp + 2f * s)
            MaskFn { x, y ->
                val ax = if (vert) y - cy else x - cx; val ay = if (vert) x - cx else y - cy
                val side = if (ax < 0f) 0f else 17f
                val bump = abs(sin(ay / ps * 1.5707964f)) * 0.6f + noise(ay / ps, side + f * 2f, 3) * 0.4f
                tEdge(gap - abs(ax) + amp * (bump - 0.5f) * 2f, s)
            }
        },
        anchor = "Center",
    )

    // 32 ---------------------------------------------------------------
    fx(
        EffectType.WET_PAINT_REVEAL, "Wet paint reveal", T, "Paint drips down, uncovering the element.",
        reveal(size("Drip width", 0.3f), f("drip", "Drip length", 0f, 1f, 0.5f, TrackHint.PLAIN), seed(), soft(), fromTop("Runs from"), f("thick", "Drip thickness", 0.3f, 1.4f, 1f, TrackHint.WIDTH, "×%.2f"), goesOut()),
        viewWipe { f, s ->
            val cw = (0.04f + p("size") * 0.15f) * u
            val bh = bounds.height()
            val dl = p("drip") * 0.4f * bh * sm(0f, 0.3f, f)
            val yb = bounds.top - s + f * (bh + 2f * s)
            val grow = sm(0f, 0.1f, f); val thick = p("thick")
            MaskFn { x, y ->
                val gx = (x - bounds.left) / cw
                val k = floor(gx).toInt()
                val lx = (fr(gx) - 0.5f) * cw
                val tip = yb + dl * (0.25f + 0.75f * hash(k, 1))
                val dw = cw * (0.18f + 0.17f * hash(k, 2)) * grow * thick
                val dist = if (y <= tip) abs(lx) else sqrt(lx * lx + (y - tip) * (y - tip))
                max(tEdge(yb - y, s), tEdge(dw - dist, s))
            }
        },
    )

    // 33 ---------------------------------------------------------------
    fx(
        EffectType.LEAF_FALL_REVEAL, "Leaf fall reveal", T, "A pile of leaves blows away.",
        reveal(size("Leaf size", 0.35f), seed(), soft(), fromLeft("Wind from"), f("leaf", "Leaf width", 0.25f, 1f, 0.62f, TrackHint.WIDTH), f("spin", "Tumbling", -8f, 8f, 3f), goesOut()),
        viewWipe { f, s ->
            val cs = (0.05f + p("size") * 0.2f) * u
            val l = bounds.left; val tp = bounds.top; val bw = bounds.width(); val lw = p("leaf"); val spin = p("spin")
            MaskFn { x, y ->
                val gx = (x - l) / cs; val gy = (y - tp) / cs
                val ix = floor(gx).toInt(); val iy = floor(gy).toInt()
                val ground = tEdge((f - cl((x - l) / bw) * 0.75f - 0.1f) * bw * 0.5f, s)
                if (ground <= 0f) return@MaskFn 0f
                var cover = 0f
                for (j in -1..1) for (k in -1..1) {
                    val ax = ix + k; val ay = iy + j
                    val lcx = ax + 0.5f + (hash(ax, ay, 1) - 0.5f) * 0.6f; val lcy = ay + 0.5f + (hash(ax, ay, 2) - 0.5f) * 0.6f
                    val h3 = hash(ax, ay, 3)
                    val key = cl(lcx * cs / bw) * 0.6f + h3 * 0.4f
                    val q = cl((f - key * 0.75f) / 0.25f)
                    if (q >= 1f) continue
                    val sc = 1f - q
                    val th = hash(ax, ay, 4) * PIF + q * spin
                    val c = cos(th); val sn = sin(th)
                    val qx = gx - (lcx + q * 0.8f); val qy = gy - (lcy - q * 0.4f)
                    val lx = (qx * c + qy * sn) / (1.05f * sc); val ly = (-qx * sn + qy * c) / (lw * sc)
                    cover = max(cover, tEdge((1f - sqrt(lx * lx + ly * ly)) * lw * sc * cs, s))
                }
                min(ground, 1f - cover)
            }
        },
    )

    // 34 ---------------------------------------------------------------
    fx(
        EffectType.SNOW_MELT_REVEAL, "Snow melt reveal", T, "Snow cover melts in blotches.",
        reveal(size("Blotch size", 0.5f), seed(), soft(), f("edge", "Edges melt first", 0f, 5f, 1f, format = "×%.1f"), wide(), wayShapes()),
        viewWipe { f, s ->
            val sc = (0.1f + p("size") * 0.5f) * rad
            val eb = 0.3f * rad
            val m = s / (0.6f * sc)
            val ed0 = p("edge")
            val thr = -0.15f * ed0 - m + f * (1.2f + 0.15f * (ed0 - 1f) + 2f * m)
            MaskFn { x, y ->
                val ed = min(min(x - bounds.left, bounds.right - x), min(y - bounds.top, bounds.bottom - y))
                val edge = 1f - cl(ed / eb) // the edges melt first
                val nv = fbm(x / sc, y / sc, 1) * 0.75f + noise(x / (sc * 0.25f), y / (sc * 0.25f), 9) * 0.25f - edge * 0.15f * ed0
                tEdge((thr - nv) * sc * 0.6f, s)
            }
        },
    )

    // 35 ---------------------------------------------------------------
    fx(
        EffectType.BUBBLE_BURST_REVEAL, "Bubble burst reveal", T, "A layer of bubbles pops, revealing the element.",
        reveal(size("Bubble size", 0.3f), seed(), soft(), order("All over"), f("pop", "Pop time", 0.3f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), wide(), wayShapes()),
        viewWipe { f, s ->
            val cs = (0.04f + p("size") * 0.2f) * u; val order = i("order")
            val pw = 0.15f * p("pop"); val late = 0.85f - 0.15f * (p("pop") - 1f)
            MaskFn { x, y ->
                val v = vor(x - cx, y - cy, cs, 0); val f1 = v[0]; val id = if (order == 0) v[2] else startAt(order, x, y) * 0.7f + v[2] * 0.3f
                val q = cl((f - id * late) / pw)
                when {
                    q <= 0f -> 0f
                    q >= 0.999f -> 1f
                    else -> { val k = 1f - q; tEdge(((1f - k * k * k) * 1.6f - f1) * cs, s) }
                }
            }
        },
    )

    // 36 ---------------------------------------------------------------
    fx(
        EffectType.OIL_SPILL_REVEAL, "Oil spill reveal", T, "A black slick retreats in smooth lobes.",
        reveal(n("lobes", "Lobes", 2, 9, 5, TrackHint.PLAIN), seed(), soft(), f("deep", "Lobe depth", 0f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("spin", "Turns while opening", -6f, 6f, 1.2f), wide(), wayAround()),
        viewWipe { f, s ->
            val nl = i("lobes").coerceAtLeast(1).toFloat()
            val ph1 = hash(1, 0) * TAU; val ph2 = hash(2, 0) * TAU
            val deep = p("deep").coerceIn(0f, 2f)
            // deeper lobes start further out, so that nothing shows at first
            val r0 = t2Far() * 1.6f * (1f - f) * (if (deep > 1f) 0.66f / (1f - 0.34f * deep) else 1f)
            val rot = f * p("spin")
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val th = atan2(dy, dx)
                val lob = 1f + 0.22f * deep * sin(th * nl + ph1 + rot) + 0.12f * deep * sin(th * (nl + 2f) - ph2 - rot * 1.7f)
                tEdge(sqrt(dx * dx + dy * dy) - r0 * lob, s)
            }
        },
        anchor = "Center",
    )

    // 37 ---------------------------------------------------------------
    fx(
        EffectType.MOSS_CREEP_REVEAL, "Moss creep reveal", T, "Green patches spread across, showing the picture in them.",
        reveal(ang("angle", "Direction", 0f), size("Clump size", 0.35f), seed(), soft(), f("lead", "Straight front", 0f, 0.95f, 0.5f), goesOut()),
        viewWipe { f, s ->
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val ext = t2Ext(ca, sa)
            val cs = (0.05f + p("size") * 0.2f) * u
            val sc = cs * 0.5f; val lead = p("lead"); val rest = (1f - lead) / 0.5f; val k1 = 0.32f * rest; val k2 = 0.18f * rest
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val pn = cl((dx * ca + dy * sa) / ext * 0.5f + 0.5f)
                val f1 = vor(dx, dy, cs, 3)[0]
                val key = pn * lead + cl(f1 / 1.2f) * k1 + noise(x / sc, y / sc, 6) * k2
                tEdge((f * 1.1f - 0.05f - key) * rad * 1.5f, s)
            }
        },
    )

    // 38 ---------------------------------------------------------------
    fx(
        EffectType.LAVA_FLOW_REVEAL, "Lava flow reveal", T, "A glowing flow advances and cools to the image.",
        reveal(ang("angle", "Flow direction", 90f), size("Tongue width", 0.4f), seed(), soft(), f("tongue", "Tongue length", 0f, 1f, 0.35f, TrackHint.HEIGHT), goesOut()),
        viewWipe { f, s ->
            val a = Math.toRadians(p("angle").toDouble()); val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
            val ext = t2Ext(ca, sa)
            val lw = (0.08f + p("size") * 0.35f) * u
            val amp = ext * p("tongue")
            val front = -ext - amp - s + f * (2f * ext + 2f * amp + 2f * s)
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val al = dx * ca + dy * sa; val ac = -dx * sa + dy * ca
                val tg = (noise(ac / lw, f * 1.5f, 2) * 0.75f + noise(ac / (lw * 0.35f), f * 2f, 5) * 0.25f - 0.5f) * 2f * amp
                tEdge(front + tg - al, s)
            }
        },
    )

    // 39 ---------------------------------------------------------------
    fx(
        EffectType.RIPPLE_DISSOLVE, "Ripple dissolve", T, "Ripples across the surface fade the picture in.",
        reveal(n("rings", "Ripples", 2, 16, 6, TrackHint.PLAIN), ch("shape", "Ripple shape", 0, *SHAPE_METRICS), f("wob", "Ripple strength", 0f, 1f, 0.3f), n("run", "Waves pass by", -8, 8, 3, TrackHint.PLAIN), wide(), wayAround()),
        viewWipe { f, _ ->
            val far = t2Far()
            val wl = far / i("rings").coerceAtLeast(1)
            val wob = p("wob") * sin(f * PIF); val shape = i("shape"); val run = i("run").toFloat()
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val d = shapeLen(dx, dy, shape)
                val v = (f * 1.6f - cl(d / far) * 0.6f) * 1.3f - 0.15f + wob * sin(d / wl * TAU - f * TAU * run)
                sm(0f, 1f, v)
            }
        },
        anchor = "Center",
    )

    // 40 ---------------------------------------------------------------
    fx(
        EffectType.GRAIN_FADE, "Grain fade", T, "Film grain thickens into the image.",
        reveal(size("Grain size", 0.2f), n("flick", "Flicker / loop", 0, 48, 24, TrackHint.PLAIN), seed(), order("All over"), wide("Grain stretch")),
        viewWipe { f, _ ->
            val gs = max(1f, (0.003f + p("size") * 0.015f) * u)
            val fk = step(i("flick")) * 31; val order = i("order")
            MaskFn { x, y ->
                val h = hash(floor(x / gs).toInt(), floor(y / gs).toInt(), fk)
                val key = if (order == 0) h else startAt(order, x, y) * 0.75f + h * 0.25f
                cl((f - key * 0.8f) / 0.2f)
            }
        },
    )

    // 58 ---------------------------------------------------------------
    fx(
        EffectType.TETRIS_DROP, "Tetris drop", T, "Block-shaped pieces fall into place.",
        reveal(size("Block size", 0.3f), seed(), soft(), fromBottom("Piles up from"), f("row", "Row by row", 0f, 1f, 0.75f), goesOut()),
        viewWipe { f, s ->
            val cs = (0.03f + p("size") * 0.12f) * u
            val rows2 = max(1f, ceil(bounds.height() / (2f * cs)))
            val rowW = p("row"); val any = 1f - rowW
            val l = bounds.left; val bt = bounds.bottom
            MaskFn { x, y ->
                val col = floor((x - l) / cs).toInt(); val row = floor((bt - y) / cs).toInt()
                val rr = Math.floorDiv(row, 2); val rowB = row - rr * 2
                val c2 = col + if ((rr and 1) == 1) 2 else 0
                val rx = Math.floorDiv(c2, 4); val lc = c2 - rx * 4
                val hr = hash(rx, rr, 5)
                val pi = when {
                    hr < 0.33f -> rowB                                    // two I pieces
                    hr < 0.66f -> if (lc < 2) 0 else 1                    // two O pieces
                    rowB == 1 -> if (lc <= 2) 0 else 1                    // L + J
                    else -> if (lc == 0) 0 else 1
                }
                val key = cl(rr / rows2) * rowW + hash(rx, rr * 2 + pi, 6) * any
                val q = cl((f - key * 0.85f) / 0.15f)
                if (q >= 0.999f) 1f else {
                    val ly = y - (bt - (rr * 2 + 2) * cs)
                    tEdge(q * q * (2f * cs + 2f * s) - s - ly, s)
                }
            }
        },
    )

    // 59 ---------------------------------------------------------------
    fx(
        EffectType.DOMINO_CASCADE, "Domino cascade reveal", T, "Dominoes topple to uncover the picture.",
        reveal(size("Domino width", 0.3f), soft(), fromLeft("Falls from"), f("tall", "Domino height", 1f, 6f, 2.5f, TrackHint.HEIGHT, "×%.1f"), goesOut()),
        viewWipe { f, s ->
            val cw = (0.03f + p("size") * 0.12f) * u; val rh = cw * p("tall")
            val ncols = max(1f, bounds.width() / cw); val nrows = max(1f, bounds.height() / rh)
            val l = bounds.left; val tp = bounds.top
            MaskFn { x, y ->
                val k = floor((x - l) / cw); val r = floor((y - tp) / rh)
                val q = cl((f - (cl(k / ncols) * 0.8f + cl(r / nrows) * 0.2f) * 0.75f) / 0.25f)
                when {
                    q <= 0f -> 0f
                    q >= 0.999f -> 1f
                    else -> {
                        val th = q * q * 1.5707964f; val c = cos(th); val sn = sin(th)
                        val px = x - (l + (k + 1f) * cw); val py = y - (tp + (r + 1f) * rh) // from the pivot (bottom right)
                        val a = px * c + py * sn; val b = -px * sn + py * c
                        val d = min(min(-a, a + cw), min(-b, b + rh)) + s
                        1f - tEdge(d, s)
                    }
                }
            }
        },
    )

    // 60 ---------------------------------------------------------------
    fx(
        EffectType.ZIPPER_OPEN, "Zipper open", T, "A zipper pulls open across the element.",
        reveal(size("Teeth size", 0.3f), soft(), fromTop("Opens from"), f("open", "Opening width", 0.15f, 2f, 0.5f, TrackHint.WIDTH), goesOut()),
        viewWipe { f, s ->
            val ta = (0.008f + p("size") * 0.03f) * u; val tp = ta * 2.5f; val spr = p("open")
            val halfW = max(cx - bounds.left, bounds.right - cx)
            val sy = bounds.top - s / spr + f * (bounds.height() + (halfW + 2f * ta + 2f * s) / spr)
            MaskFn { x, y ->
                val ax = x - cx
                val sq = (sin(TAU * (y / tp + if (ax < 0f) 0f else 0.5f)) * 4f).coerceIn(-1f, 1f)
                tEdge((sy - y) * spr + ta * (sq - 1f) - abs(ax), s)
            }
        },
        anchor = "Center",
    )

    // 61 ---------------------------------------------------------------
    fx(
        EffectType.DATA_STREAM_IN, "Data stream in", T, "Columns of characters resolve into the image.",
        reveal(size("Character size", 0.3f), n("flick", "Changes / loop", 0, 48, 12, TrackHint.PLAIN), seed(), fromTop("Streams from"), f("trail", "Trail length", 0.05f, 1.5f, 0.35f, TrackHint.HEIGHT), goesOut()),
        viewWipe { f, _ ->
            val cw = (0.02f + p("size") * 0.08f) * u; val chh = cw * 1.4f
            val bh = bounds.height(); val trail = p("trail") * bh + chh
            val fk = step(i("flick"))
            val l = bounds.left; val tp = bounds.top
            MaskFn { x, y ->
                val k = floor((x - l) / cw).toInt(); val row = floor((y - tp) / chh).toInt()
                val dk = hash(k, 0, 1) * 0.4f
                val head = tp + cl((f - dk) / 0.6f) * (bh + trail + chh)
                val v = head - (tp + (row + 0.5f) * chh)
                when {
                    v >= trail -> 1f
                    v <= 0f -> 0f
                    else -> {
                        val lx = fr((x - l) / cw); val ly = fr((y - tp) / chh)
                        if (lx < 0.15f || lx > 0.85f || ly < 0.1f || ly > 0.9f) 0f else {
                            val bx = floor((lx - 0.15f) / 0.7f * 3f).toInt(); val by = floor((ly - 0.1f) / 0.8f * 5f).toInt()
                            if (hash(k, row * 16 + by * 3 + bx, fk) < 0.55f) 1f else 0f
                        }
                    }
                }
            }
        },
    )

    // 62 ---------------------------------------------------------------
    fx(
        EffectType.SCANLINE_FILL, "Scanline fill", T, "Lines fill one after another, top to bottom.",
        reveal(size("Line height", 0.15f), soft(), fromTop("Starts at"), ch("run", "Lines run", 0, "All the same way", "Back and forth", "From the middle"), goesOut()),
        viewWipe { f, s ->
            val lh = max(1f, (0.006f + p("size") * 0.04f) * u)
            val total = f * max(1f, ceil(bounds.height() / lh))
            val bw = bounds.width(); val run = i("run")
            MaskFn { x, y ->
                val fl = cl(total - floor((y - bounds.top) / lh))
                val along = when (run) {
                    1 -> if ((floor((y - bounds.top) / lh).toInt() and 1) == 0) x - bounds.left else bounds.right - x
                    2 -> abs(x - bounds.left - bw * 0.5f) * 2f
                    else -> x - bounds.left
                }
                tEdge(fl * (bw + 2f * s) - s - along, s)
            }
        },
    )

    // 63 ---------------------------------------------------------------
    fx(
        EffectType.PIXEL_RAIN_REVEAL, "Pixel rain reveal", T, "Pixels fall into position column by column.",
        reveal(size("Pixel size", 0.25f), seed(), fromTop("Falls from"), ch("order", "Columns", 0, "Left to right", "Right to left", "From the middle", "Random"), goesOut()),
        viewWipe { f, _ ->
            val cs = (0.02f + p("size") * 0.1f) * u
            val ncols = max(1f, ceil(bounds.width() / cs)); val rows = max(1f, ceil(bounds.height() / cs))
            val order = i("order")
            val l = bounds.left; val tp = bounds.top; val bt = bounds.bottom
            MaskFn { x, y ->
                val k = floor((x - l) / cs); val j = floor((bt - y) / cs)
                val rk = hash(k.toInt(), 0, 3)
                val ck = when (order) {
                    1 -> 1f - cl((k + 1f) / ncols)
                    2 -> cl(abs(k + 0.5f - ncols * 0.5f) * 2f / ncols)
                    3 -> rk
                    else -> cl(k / ncols)
                } * 0.7f + rk * 0.1f
                val cnt = cl((f - ck * 0.6f) / 0.52f) * rows
                val m = floor(cnt)
                when {
                    j < m -> 1f
                    m >= rows -> 0f
                    else -> {
                        val ph = cnt - m
                        val y0 = tp - cs; val slot = bt - (m + 1f) * cs
                        val yt = y0 + ph * ph * (slot - y0)
                        if (y >= yt && y < yt + cs) 1f else 0f
                    }
                }
            }
        },
    )

    // 64 ---------------------------------------------------------------
    fx(
        EffectType.BINARY_RESOLVE, "Binary resolve", T, "Zeros and ones settle into the picture.",
        reveal(size("Digit size", 0.3f), n("flick", "Flips / loop", 0, 48, 12, TrackHint.PLAIN), seed(), order("All over"), ch("glyph", "Characters", 0, "0 and 1", "+ and −", "Blocks")),
        viewWipe { f, _ ->
            val cw = (0.02f + p("size") * 0.08f) * u; val chh = cw * 1.4f
            val fk = step(i("flick")) * 17; val order = i("order"); val glyph = i("glyph")
            val l = bounds.left; val tp = bounds.top
            MaskFn { x, y ->
                val ix = floor((x - l) / cw).toInt(); val iy = floor((y - tp) / chh).toInt()
                val q = cl((f - (if (order == 0) hash(ix, iy, 1) else startAt(order, l + (ix + 0.5f) * cw, tp + (iy + 0.5f) * chh) * 0.75f + hash(ix, iy, 1) * 0.25f) * 0.75f) / 0.25f)
                when {
                    q <= 0f -> 0f
                    q >= 0.999f -> 1f
                    else -> {
                        val lx = (fr((x - l) / cw) - 0.5f) * cw; val ly = (fr((y - tp) / chh) - 0.5f) * chh
                        val first = hash(ix, iy, 2 + fk) < 0.5f
                        val d = if (glyph == 1) {
                            val bar = min(cw * 0.34f - abs(lx), cw * 0.09f - abs(ly))
                            if (first) bar else max(bar, min(cw * 0.09f - abs(lx), cw * 0.34f - abs(ly)))
                        } else if (glyph == 2) {
                            min(cw * 0.42f - abs(lx), chh * 0.42f - (if (first) abs(ly) else abs(ly - chh * 0.2f) + chh * 0.2f))
                        } else if (first) min(cw * 0.09f - abs(lx), chh * 0.36f - abs(ly)) else {
                            val ex = lx / (cw * 0.28f); val ey = ly / (chh * 0.36f)
                            (0.28f - abs(sqrt(ex * ex + ey * ey) - 0.8f)) * cw * 0.3f
                        }
                        max(sm(-0.75f, 0.75f, d), sm(0.6f, 1f, q))
                    }
                }
            }
        },
    )

    // 65 ---------------------------------------------------------------
    fx(
        EffectType.BUFFERING_REVEAL, "Buffering reveal", T, "A spinner stalls, then the picture jumps in.",
        reveal(n("dots", "Dots", 5, 12, 8, TrackHint.PLAIN), n("turns", "Spins", 1, 6, 3, TrackHint.PLAIN), soft(), ch("spin", "Spin direction", 0, "Clockwise", "Counterclockwise"), f("ring", "Spinner size", 0.3f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), f("dot", "Dot size", 0.3f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f")),
        viewWipe { f, s ->
            val nd = i("dots").coerceAtLeast(1)
            val back = i("spin") == 1
            val rr = 0.35f * rad * p("ring"); val dr = 0.07f * rad * sm(0f, 0.1f, f) * p("dot")
            val jump = sm(0.8f, 0.86f, f)
            val k = 1f - cl(f / 0.8f)
            val rot = i("turns") * (1f - k * k) // slows down: stalls
            MaskFn { x, y ->
                val dx = if (back) cx - x else x - cx; val dy = y - cy
                val kk = floor(turnsOf(dy, dx) * nd - rot * nd + 0.5f)
                val ang = (kk / nd + rot) * TAU
                val ex = dx - rr * cos(ang); val ey = dy - rr * sin(ang)
                val idx = (((kk.toInt() % nd) + nd) % nd).toFloat() / nd
                val dots = tEdge(dr * (0.3f + 0.7f * idx) - sqrt(ex * ex + ey * ey), s)
                max(dots * (1f - jump), jump)
            }
        },
        anchor = "Center",
    )

    // 67 ---------------------------------------------------------------
    fx(
        EffectType.INTERLACED_LOAD, "Interlaced GIF load", T, "Every 8th row appears first and others fill in.",
        reveal(size("Row height", 0.15f), fromTop("Loads from"), goesOut()),
        viewWipe { f, _ ->
            val lh = max(1f, (0.004f + p("size") * 0.025f) * u)
            val span = bounds.height() + lh
            MaskFn { _, y ->
                val r = floor((y - bounds.top) / lh)
                val ri = r.toInt()
                val pass = when {
                    Math.floorMod(ri, 8) == 0 -> 0f
                    Math.floorMod(ri, 8) == 4 -> 1f
                    Math.floorMod(ri, 4) == 2 -> 2f
                    else -> 3f
                }
                if ((r + 0.5f) * lh < cl(f * 4f - pass) * span) 1f else 0f
            }
        },
    )

    // 69 ---------------------------------------------------------------
    fx(
        EffectType.STATIC_RESOLVE, "Static resolve", T, "TV static clears into the element.",
        reveal(size("Noise size", 0.15f), n("fps", "Frames / loop", 4, 48, 24, TrackHint.PLAIN), n("roll", "Rolling bands / loop", 0, 4, 1, TrackHint.PLAIN), seed(), f("band", "Band strength", 0f, 3f, 1f, format = "×%.1f"), wide("Grain stretch")),
        viewWipe { f, _ ->
            val gs = max(1f, (0.004f + p("size") * 0.02f) * u)
            val fk = step(i("fps")) * 13 + 5
            val roll = t * i("roll")
            val bandAmt = 0.35f * sin(f * PIF) * p("band")
            val bh = bounds.height()
            val th0 = f * 1.3f - 0.15f
            MaskFn { x, y ->
                val h = hash(floor(x / (gs * 2f)).toInt(), floor(y / gs).toInt(), fk)
                val bp = fr((y - bounds.top) / bh - roll)
                val band = sm(0.75f, 0.9f, bp) - sm(0.9f, 1f, bp)
                if (h < th0 + band * bandAmt) 1f else 0f
            }
        },
    )

    // 72 ---------------------------------------------------------------
    fx(
        EffectType.TELEPORT_BEAM, "Teleport beam", T, "A bright beam sweeps down, materializing the element.",
        reveal(size("Beam width", 0.3f), n("fps", "Sparkle frames / loop", 0, 48, 24, TrackHint.PLAIN), seed(), soft(), fromTop("Sweeps from"), f("zone", "Sparkle length", 0.02f, 1f, 0.25f, TrackHint.HEIGHT), f("grain", "Sparkle size", 0.5f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), goesOut()),
        viewWipe { f, s ->
            val bt = (0.004f + p("size") * 0.02f) * u
            val zh = p("zone") * bounds.height()
            val gs = max(1f, 0.008f * u * p("grain"))
            val fk = step(i("fps")) * 7 + 3
            val front = bounds.top - bt - s + f * (bounds.height() + zh + 2f * bt + 2f * s)
            val bhw = max(cx - bounds.left, bounds.right - cx) * (0.3f + 0.7f * sm(0f, 0.15f, f)) + s
            MaskFn { x, y ->
                val dyf = front - y // > 0: already materialized side
                val beam = min(tEdge(bt - abs(dyf), s), tEdge(bhw - abs(x - cx), s))
                val mat = when {
                    dyf >= zh -> 1f
                    dyf <= 0f -> 0f
                    else -> sm(-0.1f, 0.1f, dyf / zh * 1.2f - 0.1f - hash(floor(x / gs).toInt(), floor(y / gs).toInt(), fk))
                }
                max(beam, mat)
            }
        },
        anchor = "Center",
    )

    // 73 ---------------------------------------------------------------
    fx(
        EffectType.DEMATERIALIZE, "Dematerialize", T, "The element dissolves into sparkling particles and fades.",
        reveal(size("Particle size", 0.2f), n("twinkle", "Twinkles / loop", 0, 8, 3, TrackHint.PLAIN), seed(), soft(), ch("shape", "Particle shape", 0, *SHAPE_METRICS), order("In clouds"), wayShapes()),
        viewWipe { f, s ->
            val cs = (0.015f + p("size") * 0.06f) * u
            val tk = i("twinkle"); val shape = i("shape"); val order = i("order")
            val ns = 0.3f * rad
            MaskFn { x, y ->
                val gx = (x - cx) / cs; val gy = (y - cy) / cs
                val fx0 = floor(gx); val fy0 = floor(gy)
                val ix = fx0.toInt(); val iy = fy0.toInt()
                val h3 = hash(ix, iy, 3)
                val key = if (order == 0) noise(fx0 * cs / ns, fy0 * cs / ns, 4) * 0.5f + h3 * 0.5f else startAt(order, cx + (fx0 + 0.5f) * cs, cy + (fy0 + 0.5f) * cs) * 0.7f + h3 * 0.3f
                val q = cl((f - key * 0.7f) / 0.3f)
                when {
                    q <= 0f -> 0f
                    q >= 0.999f -> 1f
                    else -> {
                        val ex = gx - (fx0 + 0.5f + (hash(ix, iy, 1) - 0.5f) * 0.3f)
                        val ey = gy - (fy0 + 0.5f + (hash(ix, iy, 2) - 0.5f) * 0.3f)
                        val r = q * (0.95f + 0.25f * (1f - q) * sin(TAU * (tk * t + h3)))
                        tEdge((r - shapeLen(ex, ey, shape)) * cs, s)
                    }
                }
            }
        },
    )

    // 77 ---------------------------------------------------------------
    fx(
        EffectType.TYPEWRITER_STAMP_IN, "Typewriter stamp in", T, "Stamps hit one by one, building the image.",
        reveal(size("Stamp size", 0.3f), seed(), soft(), ch("order", "Order", 0, "Line by line", "Column by column", "Back and forth", "Random"), f("jit", "Crooked", 0f, 5f, 1f, format = "×%.1f"), goesOut()),
        viewWipe { f, s ->
            val cw = (0.04f + p("size") * 0.2f) * u; val chh = cw * 1.25f
            val nc = max(1f, ceil(bounds.width() / cw)); val nr = max(1f, ceil(bounds.height() / chh))
            val total = f * nc * nr; val order = i("order"); val jit = p("jit")
            val l = bounds.left; val tp = bounds.top
            MaskFn { x, y ->
                val gx = (x - l) / cw; val gy = (y - tp) / chh
                val ix = floor(gx).coerceIn(0f, nc - 1f); val iy = floor(gy).coerceIn(0f, nr - 1f)
                val ph = cl(total - when (order) {
                    1 -> ix * nr + iy
                    2 -> iy * nc + if ((iy.toInt() and 1) == 0) ix else nc - 1f - ix
                    3 -> hash(ix.toInt(), iy.toInt(), 3) * (nc * nr - 1f)
                    else -> iy * nc + ix
                })
                when {
                    ph <= 0f -> 0f
                    ph >= 0.34f -> 1f
                    else -> {
                        val e = sm(0f, 1f, ph * 3f)
                        val jx = (hash(ix.toInt(), iy.toInt(), 1) - 0.5f) * 0.08f * cw * jit
                        val jy = (hash(ix.toInt(), iy.toInt(), 2) - 0.5f) * 0.08f * chh * jit
                        val lx = (gx - ix - 0.5f) * cw - jx; val ly = (gy - iy - 0.5f) * chh - jy
                        tEdge(min(cw * 0.5f * (0.7f + 0.3f * e) - abs(lx), chh * 0.5f * (0.7f + 0.3f * e) - abs(ly)), s)
                    }
                }
            }
        },
    )

    // 79 ---------------------------------------------------------------
    fx(
        EffectType.FLASHBANG_IN, "Flash bang in", T, "A white flash covers the frame and the element is there after it.",
        reveal(n("rays", "Rays", 4, 24, 12, TrackHint.PLAIN), soft(), f("spike", "Ray length", 0f, 2f, 0.6f, TrackHint.HEIGHT), turned("Tilt"), wayAround()),
        viewWipe { f, s ->
            val nr = i("rays").coerceAtLeast(1).toFloat()
            val k = 1f - f
            val e = 1f - k * k * k * k
            val rb = e * t2Far() * 1.25f
            val am = p("spike") * (1f - e)
            MaskFn { x, y ->
                val dx = x - cx; val dy = y - cy
                val c = abs(cos(atan2(dy, dx) * nr * 0.5f)); val c2 = c * c; val c4 = c2 * c2
                tEdge(rb * (1f + am * (c4 * c4 - 0.4f)) - sqrt(dx * dx + dy * dy), s)
            }
        },
        anchor = "Center",
    )

    // 80 ---------------------------------------------------------------
    fx(
        EffectType.LENS_WIPE_SMEAR, "Lens wipe smear", T, "A hand wipes fog from a lens, revealing the element.",
        reveal(n("strokes", "Strokes", 1, 8, 3, TrackHint.PLAIN), seed(), soft(), fromTop("Starts at"), f("bow", "Curved stroke", -0.5f, 0.5f, 0.15f), goesOut()),
        viewWipe { f, s ->
            val ns = i("strokes").coerceAtLeast(1)
            val bw = bounds.width(); val bandH = bounds.height() / ns; val hb = bandH * 0.65f
            val total = f * ns
            val wn = 0.1f * rad; val bow = p("bow"); val more = max(0f, bow - 0.15f) * bw
            MaskFn { x, y ->
                val k0 = floor((y - bounds.top) / bandH).toInt()
                var best = 0f
                for (j in -1..1) {
                    val k = k0 + j
                    if (k < 0 || k >= ns) continue
                    val pk = cl(total - k)
                    if (pk <= 0f) continue
                    val dyb = y - (bounds.top + (k + 0.5f) * bandH)
                    val wav = (noise(x / wn, k * 7f, 3) - 0.5f) * 0.2f * bandH
                    val inBand = tEdge(hb + wav - abs(dyb), s)
                    val xx = if ((k and 1) == 0) x - bounds.left else bounds.right - x
                    val rel = dyb / hb
                    val xe = -0.2f * bw + pk * bw * 1.4f - bow * bw * rel * rel + pk * more // curved like a wiping hand
                    best = max(best, min(inBand, tEdge(xe - xx, s)))
                }
                best
            }
        },
    )
}
