package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Batch 6, set B: natural materials. Each effect's per-frame values come from a k6... function,
 * which the GPU port (GpuBatch6*.kt) reads too.
 */

/** A pattern cell of [lo] + size × [span] of the element's size, never below [floorPx] pixels. */
private fun Gx.k6Cell(lo: Float, span: Float, floorPx: Float) = max(floorPx, (lo + span * p("size")) * ref1)

// ---- per-frame values ------------------------------------------------------------------------------

internal fun Gx.k6Suede(): FloatArray {
    val a = Math.toRadians(p("angle").toDouble()).toFloat()
    val pos = if (sp == 0) 9f else fr(sp * t) * 2.2f - 1.1f
    return floatArrayOf(k6Cell(0.06f, 0.2f, 8f), p("keep"), pos, max(1.2f, ref1 * 0.009f), cos(a), sin(a), cx, cy, rad, p("nap"), p("grain"))
}

internal fun Gx.k6Snake(): FloatArray =
    floatArrayOf(k6Cell(0.06f, 0.1f, 8f), p("keep"), fr(sp * t), 0f, cx, cy, rad, i("pattern").toFloat(), p("keel"))

internal fun Gx.k6Croc(): FloatArray =
    floatArrayOf(k6Cell(0.09f, 0.14f, 9f), p("keep"), fr(sp * t), p("seam"), cx, cy, rad, p("bumps"))

internal fun Gx.k6Cork(): FloatArray {
    val a = TAU * sp * t
    return floatArrayOf(k6Cell(0.025f, 0.06f, 3.5f), p("keep"), cos(a), sin(a), cx, cy, rad, p("holes"), p("contrast") - 1f)
}

internal fun Gx.k6Bamboo(): FloatArray {
    val width = k6Cell(0.09f, 0.16f, 9f)
    return floatArrayOf(width, p("keep"), 0.3f * sin(TAU * sp * t), width * 2.3f * p("seg"), p("vary"))
}

internal fun Gx.k6Straw(): FloatArray =
    floatArrayOf(k6Cell(0.04f, 0.08f, 6f), p("keep"), fr(sp * t), p("gaps"), cx, cy, rad, i("weave").toFloat(), p("vary"))

internal fun Gx.k6Moss(): FloatArray {
    val tuft = k6Cell(0.04f, 0.09f, 5f)
    val a = TAU * sp * t
    val from = Math.toRadians(p("light").toDouble())
    return floatArrayOf(
        tuft, p("keep"), sin(a) * tuft * 0.2f, max(2f, tuft * 0.6f), max(4f, ref1 * 0.11f),
        sin(from).toFloat(), -cos(from).toFloat(), p("rag"), p("bloom"),
    )
}

internal fun Gx.k6Coral(): FloatArray {
    val a = TAU * sp * t
    return floatArrayOf(k6Cell(0.08f, 0.18f, 10f), p("keep"), cos(a) * 0.6f, sin(a) * 0.6f, p("pores"), p("caustic"))
}

internal fun Gx.k6Shell(): FloatArray {
    val hinge = anchorAt(0.5f, 1.02f)
    val ribs = (26f - 18f * p("size"))
    return floatArrayOf(hinge.x, hinge.y, p("keep"), fr(sp * t), floor(ribs + 0.5f), max(4f, bounds.height()), p("bands"), p("swirl") * 0.5f, p("pearl"))
}

internal fun Gx.k6Bone(): FloatArray {
    val pore = k6Cell(0.03f, 0.07f, 4f)
    val a = 0.8f * sin(TAU * sp * t) - 2.2f + Math.toRadians(p("light").toDouble()).toFloat()
    return floatArrayOf(pore, p("keep"), cos(a), sin(a), max(3f, ref1 * 0.11f), p("holes"), p("stain"))
}

internal fun Gx.k6Egg(): FloatArray {
    val a = 0.7f * sin(TAU * sp * t) - 2.2f + Math.toRadians(p("light").toDouble()).toFloat()
    return floatArrayOf(k6Cell(0.02f, 0.06f, 3.5f), p("keep"), cos(a), sin(a), max(4f, max(bounds.width(), bounds.height()) * 0.24f), p("cracks"), k6Cell(0.24f, 0.24f, 26f), p("specks"), p("gloss"))
}

internal fun Gx.k6Comb(): FloatArray =
    floatArrayOf(k6Cell(0.07f, 0.13f, 8f), p("keep"), TAU * fr(sp * t), p("fill"), 0.82f - 0.18f * (p("wall") - 1f), p("open"))

internal fun GenReg.batch6BFx() {
    val M = EffectGroup.MATERIAL

    fx(
        EffectType.SUEDE, "Suede", M,
        "Matte napped leather that changes shade when brushed (Brushes: a stroke sweeps across and turns the nap).",
        k6Params("Stroke size", 0.4f, 0.3f, "Brushes / loop", ang(def = 35f), f("nap", "Nap contrast", 0f, 2f, 1f, format = "×%.2f"), f("grain", "Grain", 0f, 3f, 1f, format = "×%.2f")),
        recolor {
            val v = k6Suede(); val hide = col("color")
            if (amt <= 0f) return@recolor null
            val sc = v[0]; val grain = v[3]; val ca = v[4]; val sa = v[5]
            PixFn { c, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                val a = px * ca + py * sa; val b = py * ca - px * sa
                val stroke = sm(0.4f, 0.6f, fbm(a / (sc * 1.8f), b / (sc * 0.45f), 1))
                val q = ((px - v[6]) * ca + (py - v[7]) * sa) / v[8] + (noise(b / (sc * 0.3f), 0.5f, 2) - 0.5f) * 0.3f
                val brushed = sm(-0.04f, 0.04f, v[2] - q) * sm(-0.04f, 0.04f, q - v[2] + 0.7f)
                val nap = lerp(stroke, 1f - stroke, brushed)
                val g = noise(px / grain, py / grain, 3) - 0.5f
                val fine = noise(a / (grain * 4f), b / grain, 4) - 0.5f
                k6Out(c, hide, v[1], 0.72f + 0.42f * nap * v[9] + g * 0.3f * v[10] + fine * 0.22f * v[10], 0f)
            }
        },
        colors = listOf(col("color", "Hide", 0xFFA9744A)),
    )

    fx(
        EffectType.SNAKESKIN, "Snakeskin", M,
        "Overlapping diamond scales with sheen.",
        k6Params("Scale size", 0.35f, 0.25f, "Sheens / loop", ch("pattern", "Pattern", 0, "Blotches", "Bands", "Diamonds", "Plain"), f("keel", "Keel shine", 0f, 4f, 1f, format = "×%.2f"), turnSpec()),
        recolor {
            val v = k6Snake(); val hi = col("color"); val lo = col("color2")
            if (amt <= 0f) return@recolor null
            val s = v[0]; val sh = s * 0.55f; val pattern = v[7].toInt()
            turned { c, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                val j0 = floor(py / sh).toInt()
                var d = 2f; var lx = 0f; var ly = 0f; var ci = 0; var cj = 0
                // the scale above lies over the one below
                var j = j0 - 1
                while (j <= j0 + 1) {
                    val off = if (j and 1 == 0) 0f else 0.5f
                    val i = floor(px / s - off).toInt()
                    val qx = (px / s - off - i - 0.5f) / 0.56f
                    val qy = (py - (j + 0.5f) * sh) / (s * 0.66f)
                    val e = abs(qx) + abs(qy)
                    if (e < 1f) { d = e; lx = qx; ly = qy; ci = i; cj = j; break }
                    j++
                }
                val bx = (ci + 0.5f) * s; val by = (cj + 0.5f) * sh
                val blot = when (pattern) {
                    1 -> sm(0.45f, 0.6f, 0.5f + 0.5f * sin(TAU * by / (s * 4.4f)))
                    2 -> sm(0.45f, 0.6f, abs(fr(bx / (s * 5f)) - 0.5f) + abs(fr(by / (s * 4.4f)) - 0.5f))
                    3 -> 0f
                    else -> sm(0.48f, 0.6f, fbm(bx / (s * 2.6f), by / (s * 2.6f), 2))
                }
                val tone = mix(hi, lo, blot)
                var k = 1.12f - 0.35f * cl(ly + 0.3f) - 0.6f * sm(0.72f, 1f, d) + (hash(ci, cj, 4) - 0.5f) * 0.22f
                val keel = cl(1f - abs(lx) * 5f) * cl(1f - d)
                val q = fr(((px - v[4]) * 0.7f + (py - v[5]) * 0.7f) / (v[6] * 2.4f) - v[2])
                val sheen = cl(1f - abs(q - 0.5f) * 4f)
                if (d > 1.5f) k = 0.4f
                k6Out(c, tone, v[1], k, keel * 0.14f * v[8] + sheen * cl(0.6f - ly * 0.5f) * (1f - d * 0.5f) * 0.35f)
            }
        },
        colors = listOf(col("color", "Scales", 0xFFB7A24E), col("color2", "Blotches", 0xFF3A2A18)),
    )

    fx(
        EffectType.CROC_LEATHER, "Crocodile leather", M,
        "Embossed square plates with dark seams (Glosses: a shine slides over the plates).",
        k6Params("Plate size", 0.4f, 0.15f, "Glosses / loop", f("seam", "Seam width", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("bumps", "Relief", 0f, 2f, 1f, format = "×%.2f"), turnSpec()),
        recolor {
            val v = k6Croc(); val hide = col("color")
            if (amt <= 0f) return@recolor null
            val s = v[0]; val seam = max(1f, s * 0.07f * v[3])
            turned { c, x, y ->
                val px = x + 0.5f + (noise((x + 0.5f) / s * 1.7f, (y + 0.5f) / s * 1.7f, 1) - 0.5f) * s * 0.28f
                val py = y + 0.5f + (noise((x + 0.5f) / s * 1.7f, (y + 0.5f) / s * 1.7f, 2) - 0.5f) * s * 0.28f
                val j = floor(py / s).toInt()
                // each row has its own plate width, so the seams don't line up
                val wid = s * (0.85f + 0.6f * hash(0, j, 3))
                val gx = px / wid + hash(0, j, 4)
                val i = floor(gx).toInt()
                val dx = (gx - i - 0.5f) * wid; val dy = py - (j + 0.5f) * s
                val cr = s * 0.28f
                val qx = abs(dx) - (wid / 2f - cr); val qy = abs(dy) - (s / 2f - cr)
                val sd = hypot(max(qx, 0f), max(qy, 0f)) + min(max(qx, qy), 0f) - cr + seam
                var k: Float; var add = 0f
                if (sd > 0f) {
                    k = 0.28f
                } else {
                    val dome = sm(0f, s * 0.26f, -sd)
                    val slope = (-dx / wid - dy / s) * (1f - dome * 0.65f)
                    k = 0.62f + 0.42f * dome + slope * 0.9f * v[7] + (hash(i, j, 5) - 0.5f) * 0.18f
                    val pit = hypot(dx / wid - (hash(i, j, 6) - 0.5f) * 0.4f, dy / s - (hash(i, j, 7) - 0.5f) * 0.4f)
                    if (pit < 0.07f) k *= 0.65f
                    val q = fr(((x + 0.5f - v[4]) + (y + 0.5f - v[5])) / (v[6] * 3f) - v[2])
                    val gloss = cl(1f - abs(q - 0.5f) * 4f)
                    add = dome * cl(0.3f - dx / wid - dy / s) * (0.1f + gloss * 0.55f)
                }
                k6Out(c, hide, v[1], k, add)
            }
        },
        colors = listOf(col("color", "Hide", 0xFF5E6B2F)),
    )

    fx(
        EffectType.CORK_BOARD, "Cork board", M,
        "Speckled tan cork with small holes (Light moves: a soft light circles over it).",
        k6Params("Grain size", 0.4f, 0.2f, "Light moves / loop", f("holes", "Holes", 0f, 1f, 0.4f), f("contrast", "Speckle contrast", 0f, 2f, 1f, format = "×%.2f")),
        recolor {
            val v = k6Cork(); val cork = col("color")
            if (amt <= 0f) return@recolor null
            val s = v[0]
            PixFn { c, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                val wx = px + (noise(px / s, py / s, 1) - 0.5f) * s * 0.9f
                val wy = py + (noise(px / s, py / s, 2) - 0.5f) * s * 0.9f
                val o = vor(wx, wy, s, 3)
                val gap = o[1]; val id = o[2]
                var k = 0.72f + 0.6f * id + 0.6f * (id - 0.5f) * v[8]
                k *= 0.82f + 0.18f * sm(0f, 0.18f, gap)
                k *= 0.9f + 0.2f * noise(px / max(1.2f, s * 0.22f), py / max(1.2f, s * 0.22f), 4)
                if (id > 0.9f) k += 0.25f
                val o2 = vor(px, py, s * 2.6f, 9)
                var add = 0f
                if (o2[2] < v[7] && o2[0] < 0.2f) k *= 0.35f else if (o2[2] < v[7] && o2[0] < 0.29f) add = 0.07f
                val dx = (px - v[4]) / v[6] - v[2] * 0.6f; val dy = (py - v[5]) / v[6] - v[3] * 0.6f
                add += 0.14f * cl(1f - (dx * dx + dy * dy))
                k6Out(c, cork, v[1], k, add)
            }
        },
        colors = listOf(col("color", "Cork", 0xFFC89460)),
    )

    fx(
        EffectType.BAMBOO, "Bamboo", M,
        "Pale green stalks with ring nodes and vertical grain (Glints: the highlight rocks across the stalks).",
        k6Params("Stalk width", 0.4f, 0.2f, "Glints / loop", f("seg", "Node spacing", 0.4f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("vary", "Mixed stalks", 0f, 1f, 0f), turnSpec()),
        recolor {
            val v = k6Bamboo(); val cane1 = col("color"); val cane2 = col("color2"); val vary = v[4]
            if (amt <= 0f) return@recolor null
            val wd = v[0]; val seg = v[3]
            turned { c, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                val i = floor(px / wd).toInt()
                val q = (px / wd - i) * 2f - 1f
                val off = hash(i, 0, 1) * seg
                val sy = py + off - q * q * wd * 0.1f
                val m = sy - floor(sy / seg) * seg - seg / 2f
                val grain = noise(px / max(1.3f, wd * 0.07f), py / (wd * 1.4f), 2) - 0.5f
                var k = (0.45f + 0.68f * sqrt(max(0f, 1f - q * q))) * (1f + (hash(i, floor(sy / seg).toInt(), 3) - 0.5f) * 0.18f) + grain * 0.28f
                var add = 0.3f * cl(1f - abs(q - v[2] + 0.15f) * 4f)
                val nw = max(1f, wd * 0.07f)
                // the node: a dark ring with a pale swollen lip above it
                if (abs(m) < nw) { k *= 0.5f; add = 0f } else if (m < -nw && m > -nw * 3f) add += 0.2f
                if (abs(q) > 0.94f) { k = 0.25f; add = 0f }
                val cane = if (vary > 0f) mix(cane1, cane2, vary * sm(0.35f, 0.65f, hash(i, 0, 9))) else cane1
                k6Out(c, cane, v[1], k, add)
            }
        },
        colors = listOf(col("color", "Cane", 0xFFB6CC6A), col("color2", "Other stalks", 0xFFD9A648)),
    )

    fx(
        EffectType.STRAW_WEAVE, "Straw weave", M,
        "Woven pale yellow strands with gaps (Glints: sunlight slides over the straw).",
        k6Params("Strand size", 0.4f, 0.15f, "Glints / loop", f("gaps", "Gaps", 0f, 1f, 0.8f), ch("weave", "Weave", 0, "Twill", "Plain"), f("vary", "Dyed strands", 0f, 1f, 0f), turnSpec()),
        recolor {
            val v = k6Straw(); val straw1 = col("color"); val straw2 = col("color2"); val plain = v[7] > 0.5f; val vary = v[8]
            if (amt <= 0f) return@recolor null
            val s = v[0]
            turned { c, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                val a = (px + py) * 0.7071f / s; val b = (py - px) * 0.7071f / s
                val ia = floor(a).toInt(); val ib = floor(b).toInt()
                val fa = a - ia; val fb = b - ib
                // two over, two under: a twill of diagonal straws
                val alongA = if (plain) ((ia + ib) and 1) == 0 else ((ia + ib) and 3) < 2
                val across = if (alongA) fa else fb
                val run = if (alongA) b else a
                val lane = if (alongA) ia else ib + 57
                val split = fr(across * 2f)
                var k = 0.62f + 0.5f * sin(PIF * across) - 0.14f * cl(1f - min(split, 1f - split) * 7f)
                k += (noise(lane * 3.1f + across * 5f, run * 0.6f, 2) - 0.5f) * 0.4f + (hash(lane, 0, 3) - 0.5f) * 0.2f
                val pos = if (plain) 2f * (if (alongA) fb else fa) else ((ia + ib) and 3) % 2 + (if (alongA) fb else fa)
                k *= 0.72f + 0.28f * sm(0f, 0.45f, min(pos, 2f - pos))
                var al = 1f
                val hole = min(min(fa, 1f - fa), min(fb, 1f - fb))
                if (((ia - ib) and 1) == 0 && abs(fa - 0.5f) > 0.3f && abs(fb - 0.5f) > 0.3f) { al = 1f - v[3]; k = 0.35f }
                else if (hole < 0.05f) k *= 0.6f
                val q = fr(((px - v[4]) + (py - v[5]) * 0.4f) / (v[6] * 2.5f) - v[2])
                val gl = cl(1f - abs(q - 0.5f) * 4f)
                val straw = if (vary > 0f && hash(lane, 0, 9) < vary) straw2 else straw1
                k6Out(c, straw, v[1], k, gl * sin(PIF * across) * 0.25f, al)
            }
        },
        colors = listOf(col("color", "Straw", 0xFFF2D67E), col("color2", "Dyed strands", 0xFFC2503C)),
    )

    fx(
        EffectType.MOSS_FUR, "Moss fur", M,
        "Soft green tufts with a velvety top light (Breezes: the tufts sway).",
        k6Params("Tuft size", 0.4f, 0.1f, "Breezes / loop", ang("light", "Light from", 0f), f("rag", "Ragged edge", 0f, 3f, 1f, format = "×%.2f"), f("bloom", "Flowers", 0f, 1f, 0f)),
        pass {
            val v = k6Moss(); val green = col("color"); val tip = col("color2"); val petal = col("color3"); val k = amt
            if (k <= 0f) return@pass null
            val tf = v[0]; val fz = v[3]; val rr = v[4]
            PassFn { src, dst ->
                val o = FloatArray(3)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val px = x + 0.5f - orgX; val py = y + 0.5f - orgY
                    // a ragged outline: the shape is read through fine noise
                    val jx = (noise(px / fz * 2.2f, py / fz * 2.2f, 1) - 0.5f) * fz * 1.6f * v[7]
                    val jy = (noise(px / fz * 2.2f, py / fz * 2.2f, 2) - 0.5f) * fz * 1.6f * v[7]
                    val c = sample(src, x + 0.5f + jx * k, y + 0.5f + jy * k)
                    if (A(c) == 0) continue
                    val vo0 = vor(px + jx * 0.8f, py + jy * 0.8f, tf, 3)
                    val f1 = vo0[0]; val id = vo0[2]
                    val above = vor(px + jx * 0.8f - v[2], py + jy * 0.8f - tf * 0.28f, tf, 3)[0]
                    val dome = cl(1f - f1 * 1.15f)
                    val crown = cl((above - f1) * 2.2f + 0.35f)
                    k6Rim(src, x, y, rr, o)
                    val top = cl((o[1] * v[5] + o[2] * v[6]) * 1.6f)
                    val fleck = hash(x - orgX, y - orgY, 7) - 0.5f
                    val sh = 0.35f + 0.5f * dome + 0.55f * crown * dome + (id - 0.5f) * 0.35f + fleck * 0.3f
                    val m = mix(green, tip, cl(crown * dome * 1.2f + top * 0.7f + id - 0.5f))
                    if (v[8] > 0f) {
                        val fl = vor(px, py, tf * 1.8f, 12)
                        if (fl[2] < v[8] && fl[0] < 0.26f) {
                            dst[i] = k6Out(c, if (fl[0] < 0.09f) tip else petal, v[1], 1.2f - fl[0], 0.05f)
                            continue
                        }
                    }
                    dst[i] = k6Out(c, m, v[1], sh + top * 0.35f, top * top * 0.18f)
                }
            }
        },
        colors = listOf(col("color", "Moss", 0xFF3F7D22), col("color2", "Tips", 0xFFC6E65A), col("color3", "Flowers", 0xFFFFF1F6)),
    )

    fx(
        EffectType.CORAL_REEF, "Coral reef", M,
        "Branching porous pink and orange surface (Currents: it sways under rippling water light).",
        k6Params("Branch size", 0.45f, 0.06f, "Currents / loop", f("pores", "Pores", 0f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("caustic", "Water light", 0f, 3f, 1f, format = "×%.2f")),
        recolor {
            val v = k6Coral(); val pink = col("color"); val orange = col("color2"); val deep = col("deep")
            if (amt <= 0f) return@recolor null
            val s = v[0]; val dot = max(3f, s * 0.17f)
            PixFn { c, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                val wx = px / s + (noise(px / s * 1.4f, py / s * 1.4f, 1) - 0.5f) * 1.1f
                val wy = py / s + (noise(px / s * 1.4f, py / s * 1.4f, 2) - 0.5f) * 1.1f
                val r1 = 1f - abs(noise(wx * 1.3f, wy * 1.3f, 3) - 0.5f) * 5f
                val r2 = 1f - abs(noise(wx * 2.7f, wy * 2.7f, 4) - 0.5f) * 6f
                val br = cl(max(r1, r2 * 0.75f))
                val hue = mix(pink, orange, sm(0.4f, 0.62f, fbm(px / (s * 2.2f), py / (s * 2.2f), 5)))
                // deep water red between the branches
                val tone = mix(deep, hue, sm(0.05f, 0.6f, br))
                var k = 0.75f + 0.5f * br
                val o = vor(px, py, dot, 6)
                var add = 0f
                if (o[0] < 0.22f * v[4]) k *= 0.62f else if (o[0] < 0.42f * v[4]) add = 0.16f * br
                val caus = 1f - abs(noise(wx * 1.6f + v[2], wy * 1.6f + v[3], 7) - 0.5f) * 8f
                add += max(0f, caus) * 0.22f * v[5]
                k6Out(c, tone, v[1], k, add)
            }
        },
        colors = listOf(col("color", "Pink", 0xFFFF5C8A), col("color2", "Orange", 0xFFFF9A3C), col("deep", "Between the branches", 0xFF7C1848)),
    )

    fx(
        EffectType.SEASHELL_RIDGE, "Seashell ridge", M,
        "Radial ridges from a hinge with pearly shading (Iridescence: the pearl colors travel).",
        listOf(
            amount(def = 1f), size("Ridge width", 0.4f), f("keep", "Picture colors", 0f, 1f, 0.25f),
            f("bands", "Bands", 0f, 10f, 3.2f, format = "%.1f"), f("swirl", "Swirl", -1f, 1f, 0f), f("pearl", "Pearl colors", 0f, 4f, 1f, format = "×%.2f"), speed("Iridescence / loop", 0, 4, 1),
        ),
        recolor {
            val v = k6Shell(); val shell = col("color"); val band = col("color2")
            if (amt <= 0f) return@recolor null
            val ribs = v[4]; val ht = v[5]
            PixFn { c, x, y ->
                val dx = x + 0.5f - v[0]; val dy = y + 0.5f - v[1]
                val r = sqrt(dx * dx + dy * dy) / ht
                val a = kotlin.math.atan2(dx, -dy) / PIF + r * v[7]
                val q = fr(a * ribs) * 2f - 1f
                val ridge = sqrt(max(0f, 1f - q * q))
                val growth = fr(r * 9f + 0.12f * ridge)
                val line = sm(0.78f, 0.9f, growth) * sm(1f, 0.94f, growth)
                val ring = sm(0.35f, 0.65f, 0.5f + 0.5f * sin(TAU * (r * v[6] + 0.1f * sin(a * 9f))))
                val tone = mix(shell, band, ring * 0.7f)
                val k = 0.62f + 0.45f * ridge - 0.18f * q - 0.25f * line
                val hue = TAU * (a * 1.4f + r * 1.1f - v[3])
                val pearl = 0.16f * ridge * v[8]
                val o = k6Out(c, tone, v[2], k, ridge * ridge * ridge * 0.1f)
                val kk = amt * pearl
                rgb(A(o), rf(o) + kk * sin(hue), gf(o) + kk * sin(hue + TAU / 3f), bf(o) + kk * sin(hue + 2f * TAU / 3f))
            }
        },
        colors = listOf(col("color", "Shell", 0xFFFFE6D2), col("color2", "Bands", 0xFFE8907A)),
    )

    fx(
        EffectType.BONE_MATERIAL, "Bone", M,
        "Pale porous surface with yellowed shadow areas (Light moves: the light rocks side to side).",
        k6Params("Pore size", 0.4f, 0.1f, "Light moves / loop", ang("light", "Light angle", 0f), f("holes", "Pores", 0f, 1f, 0.55f), f("stain", "Yellowing", 0f, 2f, 1f, format = "×%.2f")),
        pass {
            val v = k6Bone(); val bone = col("color"); val age = col("color2"); val k = amt
            if (k <= 0f) return@pass null
            val pore = v[0]; val r = v[4]
            PassFn { src, dst ->
                val o = FloatArray(3)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val px = x + 0.5f - orgX; val py = y + 0.5f - orgY
                    k6Rim(src, x, y, r * (0.82f + 0.36f * hash(x - orgX, y - orgY, 11)), o)
                    val rim = cl((1f - o[0]) * 2f)
                    val facing = o[1] * v[2] + o[2] * v[3]
                    val blot = fbm(px / (pore * 6f), py / (pore * 6f), 2)
                    val shadow = cl(rim * (0.75f - facing) + (0.55f - lum(c)) * 0.9f + (blot - 0.55f) * 2f)
                    val wx = px + (noise(px / pore, py / pore, 3) - 0.5f) * pore
                    val vo0 = vor(wx, py, pore, 4)
                    val f1 = vo0[0]; val id = vo0[2]
                    var sh = 1.02f - rim * 0.3f + facing * 0.3f + (noise(px / (pore * 0.4f), py / (pore * 0.4f), 5) - 0.5f) * 0.1f
                    var add = 0f
                    if (id < v[5]) {
                        val hole = 0.1f + id * 0.35f
                        if (f1 < hole) sh *= 0.62f else if (f1 < hole + 0.12f) add = 0.06f
                    }
                    val tone = mix(bone, age, cl(shadow * v[6]))
                    val keep = v[1]
                    val cr = lerp(rf(tone), rf(c), keep) * sh + add
                    val cg = lerp(gf(tone), gf(c), keep) * sh + add
                    val cb = lerp(bf(tone), bf(c), keep) * sh + add
                    dst[i] = rgb(A(c), lerp(rf(c), cl(cr), k), lerp(gf(c), cl(cg), k), lerp(bf(c), cl(cb), k))
                }
            }
        },
        colors = listOf(col("color", "Bone", 0xFFF4EEDC), col("color2", "Yellowing", 0xFFC09A4E)),
    )

    fx(
        EffectType.EGGSHELL, "Eggshell", M,
        "Smooth speckled shell with hairline cracks (Gleams: the highlight rocks across).",
        k6Params("Speckle size", 0.4f, 0.1f, "Gleams / loop", f("cracks", "Cracks", 0f, 1f, 0.6f), f("specks", "Speckles", 0f, 1f, 0.45f), f("gloss", "Gloss", 0f, 2.5f, 1f, format = "×%.2f"), ang("light", "Light angle", 0f)),
        pass {
            val v = k6Egg(); val shell = col("color"); val speck = col("color2"); val k = amt
            if (k <= 0f) return@pass null
            val sp0 = v[0]; val r = v[4]; val cs = v[6]
            PassFn { src, dst ->
                val o = FloatArray(3)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]
                    if (A(c) == 0) continue
                    val px = x + 0.5f - orgX; val py = y + 0.5f - orgY
                    k6Rim(src, x, y, r * (0.82f + 0.36f * hash(x - orgX, y - orgY, 11)), o)
                    val nx = o[1]; val ny = o[2]
                    val nz = sqrt(max(0f, 1f - nx * nx - ny * ny))
                    val d = nx * v[2] * 0.75f + ny * v[3] * 0.75f + nz * 0.66f
                    val hx = nx - v[2] * 0.42f; val hy = ny - v[3] * 0.42f
                    val hl = cl(1f - (hx * hx + hy * hy) * 7f)
                    var sh = 0.66f + 0.42f * cl(d) - 0.12f * cl((1f - o[0]) * 2f)
                    var tone = shell
                    val vs = vor(px, py, sp0, 3)
                    if (vs[2] < v[7] && vs[0] < 0.1f + vs[2] * 0.5f) tone = mix(shell, speck, 0.45f + vs[2])
                    val wx = px + (noise(px / cs * 5f, py / cs * 5f, 4) - 0.5f) * cs * 0.3f
                    val wy = py + (noise(px / cs * 5f, py / cs * 5f, 5) - 0.5f) * cs * 0.3f
                    var add = hl * hl * 0.35f * v[8]
                    if (v[5] > 0f) {
                        val where = sm(0.66f - 0.5f * v[5], 0.74f - 0.5f * v[5], noise(px / (cs * 0.6f), py / (cs * 0.6f), 6))
                        if (where > 0f) {
                            val crack = cl(max(0.45f, sp0 * 0.07f) - vor(wx, wy, cs, 7)[1] * cs * 0.5f + 0.4f) * where
                            sh *= 1f - 0.65f * crack
                        }
                    }
                    dst[i] = k6Out(c, tone, v[1], sh, add)
                }
            }
        },
        colors = listOf(col("color", "Shell", 0xFFF3DCC0), col("color2", "Speckles", 0xFF7A4A28)),
    )

    fx(
        EffectType.HONEYCOMB_MAT, "Honeycomb", M,
        "Hex wax cells, partly filled with glowing honey (Glows: the honey pulses).",
        k6Params("Cell size", 0.4f, 0.15f, "Glows / loop", f("fill", "Honey", 0f, 1f, 0.55f), f("wall", "Wall thickness", 0.3f, 3f, 1f, TrackHint.WIDTH, "×%.2f"), f("open", "Empty cells open", 0f, 1f, 0f), turnSpec()),
        recolor {
            val v = k6Comb(); val wax = col("color"); val honey = col("color2")
            if (amt <= 0f) return@recolor null
            val wl = v[4]; val s = v[0]; val rowH = s * 1.7320508f
            turned { c, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                // the nearer of two offset rectangular grids of centers
                val ax = floor(px / s).toInt(); val ay = floor(py / rowH).toInt()
                val adx = px - (ax + 0.5f) * s; val ady = py - (ay + 0.5f) * rowH
                val bx = floor(px / s - 0.5f).toInt(); val by = floor(py / rowH - 0.5f).toInt()
                val bdx = px - (bx + 1f) * s; val bdy = py - (by + 1f) * rowH
                val first = adx * adx + ady * ady < bdx * bdx + bdy * bdy
                val dx = if (first) adx else bdx; val dy = if (first) ady else bdy
                val i = if (first) ax * 2 else bx * 2 + 1
                val j = if (first) ay * 2 else by * 2 + 1
                val e = max(abs(dx), abs(dx) * 0.5f + abs(dy) * 0.8660254f) / (s * 0.5f)
                var k: Float; var add = 0f; var tone = wax; var al = 1f
                if (e > wl) {
                    k = 1.08f - 0.35f * (e - wl) / 0.18f - 0.25f * dy / s
                    add = if (e < wl + 0.07f) 0.16f else 0f
                } else if (hash(i, j, 1) < v[3]) {
                    tone = honey
                    val glow = 0.5f + 0.5f * sin(v[2] + hash(i, j, 2) * TAU)
                    k = 1.15f - 0.4f * e * e + 0.25f * glow
                    val hx = dx / s + 0.14f; val hy = dy / s + 0.14f
                    add = 0.12f * glow * (1f - e) + 0.55f * cl(1f - sqrt(hx * hx * 1.6f + hy * hy * 4f) * 7f)
                } else {
                    // an empty cell: deeper toward the top wall
                    k = 0.3f + 0.3f * cl(e) + 0.35f * cl(dy / s + 0.3f)
                    al = 1f - v[5]
                }
                k6Out(c, tone, v[1], k, add, al)
            }
        },
        colors = listOf(col("color", "Wax", 0xFFF2C14E), col("color2", "Honey", 0xFFE8860C)),
    )
}
