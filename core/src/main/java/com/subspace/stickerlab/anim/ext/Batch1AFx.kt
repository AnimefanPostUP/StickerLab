package com.subspace.stickerlab.anim

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Batch 1, set A: poster, print and data-display looks. Each effect's per-frame values come from a
 * k1... function, which the GPU port (GpuBatch1*.kt) reads too, so both sides always agree.
 */

/** The size patterns are measured in: the unit, but no larger than suits a small element. */
internal val Gx.ref1: Float get() = min(u, max(bounds.width(), bounds.height()) * 1.6f).coerceAtLeast(8f)

/** A cell size of [lo] + size × [span] of [ref1], never below [floorPx] pixels. */
internal fun Gx.cell1(lo: Float, span: Float, floorPx: Float, key: String = "size") = max(floorPx, (lo + span * p(key)) * ref1)

/** [c]'s color times [k] plus [add], alpha kept. */
internal fun Gx.shade1(c: Int, k: Float, add: Float = 0f) = rgb(A(c), rf(c) * k + add, gf(c) * k + add, bf(c) * k + add)

/** [look] over the source [s] by the effect's strength. */
internal fun Gx.fin1(s: Int, look: Int) = if (amt >= 1f) look else mix(s, look, amt)

/** A pattern turned by [deg] degrees around the element's center; at 0 every place stays exactly as it was. */
internal class Turn1(deg: Float) {
    val on = deg != 0f
    val c = if (on) cos(Math.toRadians(deg.toDouble())).toFloat() else 1f
    val s = if (on) sin(Math.toRadians(deg.toDouble())).toFloat() else 0f
    /** A place (from the center) in the pattern's own directions. */
    fun x(px: Float, py: Float) = if (on) px * c + py * s else px
    fun y(px: Float, py: Float) = if (on) py * c - px * s else py
    /** Back from the pattern to the picture. */
    fun bx(mx: Float, my: Float) = if (on) mx * c - my * s else mx
    fun by(mx: Float, my: Float) = if (on) mx * s + my * c else my
}

/** 3 × 5 digits 0..9 as 15-bit codes (top row first). */
internal val DIGIT1 = intArrayOf(31599, 11415, 29671, 29647, 23497, 31183, 31215, 29330, 31727, 31695)

/** Whether digit [d] is set at column [cx] (0..2), row [cy] (0..4). */
internal fun digit1(d: Int, cx: Int, cy: Int): Boolean =
    cx in 0..2 && cy in 0..4 && (DIGIT1[d.coerceIn(0, 9)] shr ((4 - cy) * 3 + (2 - cx))) and 1 == 1

// ---- per-frame values ------------------------------------------------------------------------------

internal fun Gx.k1Duo(): FloatArray {
    val around = i("drift") == 1
    val off = (0.008f + 0.06f * p("offset")) * ref1 * (if (around) 1f else 1f + 0.35f * sin(TAU * sp * t))
    val a = Math.toRadians(p("angle").toDouble()).toFloat() + (if (around) TAU * sp * t else 0f)
    return floatArrayOf(cos(a) * off, sin(a) * off, amt, p("cover"))
}

internal fun Gx.k1Mesh(): FloatArray {
    val out = FloatArray(12)
    val orbit = 0.12f + 0.2f * p("size"); val move = i("move")
    for (j in 0 until 4) {
        val a = TAU * (sp * t + j / 4f)
        val bx = bounds.left + bounds.width() * (if (j % 2 == 0) 0.28f else 0.72f)
        val by = bounds.top + bounds.height() * (if (j < 2) 0.28f else 0.72f)
        if (move == 1) { // all four around the middle
            out[j * 2] = bounds.centerX() + cos(a) * (0.1f + orbit) * bounds.width()
            out[j * 2 + 1] = bounds.centerY() + sin(a) * (0.1f + orbit) * bounds.height()
            continue
        }
        if (move == 2) { // to the middle and out again
            val k = 1f + sin(a) * orbit * 3f
            out[j * 2] = bounds.centerX() + (bx - bounds.centerX()) * k
            out[j * 2 + 1] = bounds.centerY() + (by - bounds.centerY()) * k
            continue
        }
        out[j * 2] = bx + cos(a) * orbit * bounds.width()
        out[j * 2 + 1] = by + sin(a * (if (j % 2 == 0) 1f else -1f)) * orbit * bounds.height()
    }
    out[8] = max(4f, max(bounds.width(), bounds.height()) * 0.38f * p("blob"))
    out[9] = i("levels").toFloat()
    out[10] = amt
    return out
}

/** Swiss grid: inner rect (left, top, cell w, cell h), columns, rows, margin, step, strength. */
internal fun Gx.k1Swiss(): FloatArray {
    val m = (0.05f + 0.14f * p("margin")) * max(bounds.width(), bounds.height())
    val cols = i("cols").coerceAtLeast(2)
    val iw = max(4f, bounds.width() - 2f * m); val ih = max(4f, bounds.height() - 2.4f * m)
    val cw = max(3f, iw / cols)
    val rows = (ih / cw).roundToInt().coerceAtLeast(2)
    return floatArrayOf(
        bounds.left + m, bounds.top + m, iw / cols, ih / rows, cols.toFloat(), rows.toFloat(), m,
        (if (sp == 0) 0 else when (i("sweep")) {
            1 -> step(rows * n) % rows
            2 -> step((cols + rows) * n) % (cols + rows)
            else -> step(cols * n)
        }).toFloat(), amt, p("pairs"), p("gap"), i("sweep").toFloat(),
    )
}

internal fun Gx.k1Vapor(): FloatArray {
    val hz = bounds.top + bounds.height() * p("horizon")
    return floatArrayOf(
        hz, max(4f, bounds.bottom - hz), cell1(0.03f, 0.09f, 4f), max(1f, ref1 * 0.008f) * p("lines"),
        fr(sp * t), amt, p("reach"), bounds.centerX(),
    )
}

internal fun Gx.k1Brutal(): FloatArray {
    val bs = cell1(0.045f, 0.12f, 4f)
    val a = Math.toRadians((p("angle") + 25f * sin(TAU * sp * t)).toDouble()).toFloat()
    return floatArrayOf(bs, bs * p("wide"), cos(a) * bs * 0.55f * p("depth"), sin(a) * bs * 0.55f * p("depth"), amt, max(1f, ref1 * 0.008f), p("rough"))
}

internal fun Gx.k1Riso(): FloatArray {
    val r = (0.006f + 0.045f * p("drift")) * ref1
    val out = FloatArray(9)
    val turn = Math.toRadians(p("angle").toDouble()).toFloat()
    for (j in 0 until 3) {
        val a = TAU * j / 3f + 0.9f * sin(TAU * (sp * t + j / 3f)) + turn
        out[j * 2] = cos(a) * r; out[j * 2 + 1] = sin(a) * r
    }
    out[6] = max(1f, ref1 * 0.008f * p("speck")); out[7] = p("grain"); out[8] = p("ink")
    return out
}

internal fun Gx.k1Iso(): FloatArray {
    val r = cell1(0.025f, 0.06f, 3.5f)
    val w = p("light")
    return floatArrayOf(r, p("height") * r * 1.3f, fr(sp * t), amt, w, if (w == 0.65f) 0.35f else 1f - w, i("wave").toFloat())
}

internal fun Gx.k1PixelIso(): FloatArray {
    val tw = cell1(0.06f, 0.14f, 6f)
    val side = p("side")
    return floatArrayOf(tw, max(1f, floor(ref1 * 0.01f)), fr(sp * t), amt, if (side == 1f) 0.74f else 1f - 0.26f * side, i("tones").toFloat(), i("run").toFloat())
}

internal fun Gx.k1Voxel(): FloatArray {
    val cw = cell1(0.035f, 0.07f, 3.5f)
    val s = p("sway")
    return floatArrayOf(cw, cw * 0.7f, cw * 3f * p("height"), fr(sp * t), amt, s, if (s == 0.22f) 0.78f else 1f - s, p("windows"), i("wave").toFloat())
}

internal fun Gx.k1Bar(): FloatArray {
    val pitch = cell1(0.018f, 0.05f, 3f)
    val scan = bounds.top + bounds.height() * (0.5f + 0.42f * sin(TAU * sp * t))
    val tn = Turn1(p("angle"))
    return floatArrayOf(pitch, scan, max(1f, ref1 * 0.012f) * p("beam"), amt, tn.c, tn.s, p("wide"))
}

internal fun Gx.k1Qr(): FloatArray {
    val m = cell1(0.018f, 0.05f, 2f)
    val cols = max(1, floor(bounds.width() / m).toInt()); val rows = max(1, floor(bounds.height() / m).toInt())
    return floatArrayOf(
        m, cols.toFloat(), rows.toFloat(), (if (sp == 0) 0 else step(6 * n)).toFloat(),
        bounds.centerX() - cols * m / 2f, bounds.centerY() - rows * m / 2f, p("noise"), amt,
        p("level"), i("dots").toFloat(), p("corners"),
    )
}

internal fun Gx.k1Circuit(): FloatArray {
    val pitch = cell1(0.045f, 0.09f, 6f)
    return floatArrayOf(pitch, max(1f, pitch * 0.11f) * p("trace"), fr(sp * t), amt, p("pads"), p("edges"))
}

internal fun Gx.k1Topo(): FloatArray {
    val a = TAU * sp * t
    return floatArrayOf(
        max(1f, floor(ref1 * 0.018f)), i("levels").toFloat(), cos(a) * 0.35f, sin(a) * 0.35f,
        max(14f, ref1 * 0.2f), max(1f, floor(ref1 * 0.008f)), amt, max(3f, ref1 * 0.2f),
        p("ground"), i("major").toFloat(), p("lines"), p("labels"),
    )
}

internal fun Gx.k1Sheet(): FloatArray {
    val ls = cell1(0.014f, 0.024f, 2f)
    val play = bounds.left + bounds.width() * fr(sp * t)
    return floatArrayOf(ls, ls * 3.4f, if (sp == 0) -1e6f else play, p("notes"), amt, bounds.width().coerceAtLeast(1f),
        p("lines"), i("bar").toFloat(), i("heads").toFloat(), p("stems"))
}

internal fun Gx.k1Seis(): FloatArray {
    val gap = cell1(0.06f, 0.11f, 6f)
    val tn = Turn1(p("angle"))
    return floatArrayOf(gap, max(1.5f, ref1 * 0.014f), fr(sp * t) * 32f, amt, max(0.8f, ref1 * 0.005f) * p("pen"), p("swing"), tn.c, tn.s)
}

internal fun Gx.k1Thermal(): FloatArray {
    val x = cx + bounds.width() * 0.14f * sin(TAU * sp * t)
    val y = cy + bounds.height() * 0.1f * sin(TAU * 2 * sp * t)
    val temp = 300 + (hash(if (sp == 0) 0 else step(8 * n), 5) * 99f).toInt()
    return floatArrayOf(x, y, ref1 * 0.085f, max(1f, ref1 * 0.007f), temp.toFloat(), max(1f, floor(ref1 * 0.013f)), amt, fr(t),
        p("sight"), p("scale"))
}

/** The rainbow thermal palette, 0..1 in five steps. */
internal val THERMAL1 = intArrayOf(0xFF140A50.toInt(), 0xFF0A6CFF.toInt(), 0xFF00D28C.toInt(), 0xFFFFE600.toInt(), 0xFFFF3214.toInt(), 0xFFFFF5E6.toInt())
private val IRON1 = intArrayOf(0xFF05030F.toInt(), 0xFF4B0A82.toInt(), 0xFFB41E78.toInt(), 0xFFF06428.toInt(), 0xFFFFC31E.toInt(), 0xFFFFFFE6.toInt())
private val WHITE_HOT1 = IntArray(6) { 0xFF000000.toInt() or 0x333333 * it }
private val BLACK_HOT1 = IntArray(6) { 0xFF000000.toInt() or 0x333333 * (5 - it) }
private val GREEN_HOT1 = intArrayOf(0xFF020A04.toInt(), 0xFF08331A.toInt(), 0xFF14702F.toInt(), 0xFF3CB446.toInt(), 0xFFA0EB64.toInt(), 0xFFF0FFD2.toInt())

/** The palette picked in "Palette". */
internal fun Gx.thermal1(): IntArray = thermalColors1(i("palette"))
internal fun thermalColors1(palette: Int): IntArray = when (palette) { 1 -> IRON1; 2 -> WHITE_HOT1; 3 -> BLACK_HOT1; 4 -> GREEN_HOT1; else -> THERMAL1 }

private fun Gx.thermal(pal: IntArray, v: Float): Int {
    val q = cl(v) * 5f
    val k = min(4, q.toInt())
    return mix(pal[k], pal[k + 1], q - k)
}

internal fun GenReg.batch1AFx() {
    val S = EffectGroup.STYLIZE

    // ---------------------------------------------------------------------------------------------
    fx(
        EffectType.DUOTONE_OFFSET, "Duotone print offset", S,
        "Two ink layers slightly offset from each other.",
        listOf(amount(def = 1f), f("offset", "Offset", 0f, 1f, 0.45f), ang(def = 20f), speed("Drifts / loop", 0, 4, 1),
            ch("drift", "Drift", 0, "Back and forth", "Around"), f("cover", "Shadow ink reaches", 0.3f, 1.3f, 0.75f)),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Duo(); val i1 = col("ink1"); val i2 = col("ink2"); val pap = col("paper")
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val s1 = src[i]; val s2 = sample(src, x + 0.5f - v[0], y + 0.5f - v[1])
                    val a1 = A(s1) / 255f; val a2 = A(s2) / 255f
                    if (a1 <= 0f && a2 <= 0f) continue
                    val k1 = a1 * cl((v[3] - lum(s1)) * 2.2f)
                    val k2 = a2 * cl(0.95f - lum(s2) * 0.8f)
                    val r = rf(pap) * (1f - k1 * (1f - rf(i1))) * (1f - k2 * (1f - rf(i2)))
                    val g = gf(pap) * (1f - k1 * (1f - gf(i1))) * (1f - k2 * (1f - gf(i2)))
                    val b = bf(pap) * (1f - k1 * (1f - bf(i1))) * (1f - k2 * (1f - bf(i2)))
                    dst[i] = fin1(s1, rgb((max(a1, a2) * 255f + 0.5f).toInt(), r, g, b))
                }
            }
        },
        colors = listOf(col("ink1", "Shadow ink", 0xFF22308F), col("ink2", "Second ink", 0xFFFF5470), col("paper", "Paper", 0xFFF5EDD8)),
        clip = false,
    )

    fx(
        EffectType.MESH_POSTER, "Gradient mesh poster", S,
        "Smooth blended color blobs inside flat shapes.",
        listOf(amount(def = 1f), n("levels", "Flat shades", 2, 6, 4, TrackHint.PLAIN), size("Blob travel", 0.5f), speed("Orbits / loop", 0, 4, 1),
            ch("move", "Blobs go", 0, "Around their corners", "Around the middle", "In and out"), f("blob", "Blob softness", 0.4f, 2.5f, 1f, TrackHint.SOFTNESS, "×%.2f")),
        recolor {
            if (amt <= 0f) return@recolor null
            val v = k1Mesh()
            val cs = intArrayOf(col("c1"), col("c2"), col("c3"), col("c4"))
            val lv = v[9]
            PixFn { c, x, y ->
                var sum = 0f; var r = 0f; var g = 0f; var b = 0f
                for (j in 0 until 4) {
                    val dx = (x + 0.5f - v[j * 2]) / v[8]; val dy = (y + 0.5f - v[j * 2 + 1]) / v[8]
                    val q = dx * dx + dy * dy + 0.12f
                    val wt = 1f / (q * q)
                    sum += wt; r += rf(cs[j]) * wt; g += gf(cs[j]) * wt; b += bf(cs[j]) * wt
                }
                val step = min(lv - 1f, floor(lum(c) * lv)) / (lv - 1f)
                val k = 0.28f + 0.85f * step
                val add = max(0f, step - 0.75f) * 0.5f
                fin1(c, rgb(A(c), r / sum * k + add, g / sum * k + add, b / sum * k + add))
            }
        },
        colors = listOf(col("c1", "Blob 1", 0xFFFF4D8D), col("c2", "Blob 2", 0xFF5B5BFF), col("c3", "Blob 3", 0xFF00D1B2), col("c4", "Blob 4", 0xFFFFB02E)),
    )

    fx(
        EffectType.SWISS_GRID, "Swiss grid poster", S,
        "A strict grid of blocks of flat color, with large margins.",
        listOf(amount(def = 1f), n("cols", "Columns", 3, 14, 7, TrackHint.PLAIN), f("margin", "Margins", 0f, 1f, 0.45f, TrackHint.WIDTH), speed("Sweeps / loop", 0, 4, 1), seed(),
            f("pairs", "Double blocks", 0f, 1f, 0.35f), f("gap", "Gaps", 0f, 5f, 1f, TrackHint.WIDTH, "×%.1f"), ch("sweep", "Turns over by", 0, "Column", "Row", "Diagonal")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Swiss()
            val pap = col("paper"); val ink = col("ink"); val red = col("accent"); val blue = col("second")
            val cols = v[4].toInt(); val rows = v[5].toInt(); val m = v[6]; val st = v[7].toInt(); val sweep = v[11].toInt()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val gx = (x + 0.5f - v[0]) / v[2]; val gy = (y + 0.5f - v[1]) / v[3]
                    var out = pap
                    if (gx >= 0f && gy >= 0f && gx < cols && gy < rows) {
                        val ci = gx.toInt(); val cj = gy.toInt()
                        val pair = hash(ci / 2, cj, 4) < v[9]
                        val left = if (pair) ci / 2 * 2 else ci
                        val wide = if (pair) 2 else 1
                        val gap = max(0.6f, v[2] * 0.05f * v[10])
                        val inX = (gx - left) * v[2]
                        if (inX > gap && inX < wide * v[2] - gap && (gy - cj) * v[3] > gap && (gy - cj) * v[3] < v[3] - gap) {
                            var c = sample(src, v[0] + (left + wide * 0.5f) * v[2], v[1] + (cj + 0.5f) * v[3])
                            if (A(c) < 100) c = s
                            val l = lum(c)
                            out = if (l < 0.3f) ink else if (l < 0.5f) blue else if (l < 0.7f) red else if (l < 0.86f) col("warm") else pap
                            // one column at a time turns over
                            if (st > 0 && ((if (sweep == 1) cj else if (sweep == 2) ci + cj else ci) + 1) == st && hash(cj, ci, 9) < 0.5f) out = if (out == pap) red else pap
                        }
                    } else if (gy >= rows) {
                        // the small type under the grid: two bars
                        val below = (y + 0.5f - (v[1] + rows * v[3])) / m
                        if (below > 0.3f && below < 0.5f && gx >= 0f && gx < cols * 0.62f) out = ink
                        else if (below > 0.66f && below < 0.78f && gx >= 0f && gx < cols * 0.34f) out = red
                    }
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(
            col("paper", "Paper", 0xFFF2EFE6), col("ink", "Black", 0xFF17171A), col("accent", "Red", 0xFFE5332A),
            col("second", "Blue", 0xFF1F4E9C), col("warm", "Yellow", 0xFFF2B431),
        ),
    )

    fx(
        EffectType.BAUHAUS_SHAPES, "Bauhaus shapes", S,
        "Circles, triangles and squares arranged over the image in primary colors.",
        listOf(amount("Opacity", 0.85f), size("Shape size", 0.5f), n("count", "Shapes", 3, 14, 7, TrackHint.PLAIN), speed("Turns / loop", 0, 4, 1), seed(),
            ch("shape", "Shapes drawn", 0, "Mixed", "Circles", "Triangles", "Squares", "Half circles"), ch("ink", "Colors", 0, "Mix where they cross", "Solid"), b("lines", "Construction lines", true)),
        draw { c, pt ->
            if (amt <= 0f) return@draw false
            val cnt = i("count")
            val cols = intArrayOf(col("red"), col("yellow"), col("blue"))
            val base = max(bounds.width(), bounds.height()) * (0.1f + 0.2f * p("size"))
            val path = Path()
            // thin black construction lines first
            stroke(pt, 0xFF151515.toInt(), max(1f, ref1 * 0.012f)); pt.alpha = (amt * 230).toInt()
            if (i("lines") == 1) {
                c.drawLine(bounds.left, bounds.top + bounds.height() * 0.72f, bounds.right, bounds.top + bounds.height() * 0.3f, pt)
                c.drawLine(bounds.left + bounds.width() * 0.22f, bounds.top, bounds.left + bounds.width() * 0.22f, bounds.bottom, pt)
            }
            val shape = i("shape"); val solid = i("ink") == 1
            for (k in 0 until cnt) {
                // the golden spiral spreads the shapes without clumps
                val a = k * 2.399f + hash(1, 2) * TAU
                val rr = sqrt((k + 0.5f) / cnt) * 0.55f
                val x = bounds.centerX() + cos(a) * rr * bounds.width()
                val y = bounds.centerY() + sin(a) * rr * bounds.height()
                val sz = base * (0.45f + 0.75f * hash(k, 3)) * (1f + 0.08f * sin(TAU * (sp * t + hash(k, 4))))
                val dir = if (hash(k, 5) < 0.5f) 1f else -1f
                val kind = if (shape == 0) k % 4 else shape - 1
                fill(pt, cols[k % 3]); pt.alpha = (amt * 235).toInt()
                if (!solid) pt.blendMode = BlendMode.MULTIPLY
                c.save(); c.translate(x, y)
                c.rotate(hash(k, 6) * 360f + 360f * sp * t * dir * (if (kind == 0) 0f else 1f))
                when (kind) {
                    0 -> c.drawCircle(0f, 0f, sz * 0.5f, pt)
                    1 -> { path.reset(); path.moveTo(0f, -sz * 0.62f); path.lineTo(sz * 0.54f, sz * 0.31f); path.lineTo(-sz * 0.54f, sz * 0.31f); path.close(); c.drawPath(path, pt) }
                    2 -> c.drawRect(-sz * 0.4f, -sz * 0.4f, sz * 0.4f, sz * 0.4f, pt)
                    else -> c.drawArc(RectF(-sz * 0.55f, -sz * 0.55f, sz * 0.55f, sz * 0.55f), 0f, 180f, true, pt)
                }
                c.restore()
            }
            true
        },
        colors = listOf(col("red", "Red", 0xFFE0301E), col("yellow", "Yellow", 0xFFFFC400), col("blue", "Blue", 0xFF1B55C4)),
        blend = ModBlend.OVER, clip = false,
    )

    fx(
        EffectType.MEMPHIS_CONFETTI, "Memphis confetti", S,
        "Squiggles, dots and triangles floating over the picture.",
        listOf(amount("Opacity", 1f), size("Piece size", 0.45f), n("count", "Pieces", 4, 40, 16, TrackHint.PLAIN), speed("Bobs / loop", 0, 5, 1), seed(),
            ch("shape", "Pieces drawn", 0, "Mixed", "Squiggles", "Triangles", "Dots", "Rings"), f("swing", "Swing", 0f, 180f, 18f, TrackHint.ANGLE, "%.0f°")),
        draw { c, pt ->
            if (amt <= 0f) return@draw false
            val cnt = i("count")
            val cols = intArrayOf(col("pink"), col("teal"), col("yellow"))
            val bw = bounds.width() * 1.2f; val bh = bounds.height() * 1.2f
            val perRow = ceil(sqrt(cnt.toFloat())).toInt()
            val rows = ceil(cnt / perRow.toFloat()).toInt()
            val sz = max(3f, max(bounds.width(), bounds.height()) * (0.04f + 0.1f * p("size")))
            val path = Path()
            val black = col("line"); val shape = i("shape"); val swing = p("swing")
            for (k in 0 until cnt) {
                val x = bounds.centerX() - bw / 2f + (k % perRow + 0.15f + 0.7f * hash(k, 1)) * bw / perRow + sin(TAU * (sp * t + hash(k, 3))) * sz * 0.25f
                val y = bounds.centerY() - bh / 2f + (k / perRow + 0.15f + 0.7f * hash(k, 2)) * bh / rows + cos(TAU * (sp * t + hash(k, 4))) * sz * 0.35f
                val col = cols[(hash(k, 5) * 3f).toInt() % 3]
                val alpha = (amt * 255).toInt()
                c.save(); c.translate(x, y); c.rotate(hash(k, 6) * 360f + swing * sin(TAU * (sp * t + hash(k, 7))))
                when (if (shape == 0) k % 4 else shape - 1) {
                    0 -> { // squiggle
                        path.reset(); path.moveTo(-sz, 0f)
                        for (q in 1..16) path.lineTo(-sz + q * sz / 8f, sin(q / 16f * TAU * 2f) * sz * 0.3f)
                        stroke(pt, black, sz * 0.38f); pt.alpha = alpha; c.drawPath(path, pt)
                        stroke(pt, col, sz * 0.2f); pt.alpha = alpha; c.drawPath(path, pt)
                    }
                    1 -> { // triangle with a hard shadow
                        path.reset(); path.moveTo(0f, -sz * 0.7f); path.lineTo(sz * 0.62f, sz * 0.4f); path.lineTo(-sz * 0.62f, sz * 0.4f); path.close()
                        fill(pt, black); pt.alpha = alpha; c.save(); c.translate(sz * 0.18f, sz * 0.18f); c.drawPath(path, pt); c.restore()
                        fill(pt, col); pt.alpha = alpha; c.drawPath(path, pt)
                    }
                    2 -> { // a patch of small dots
                        fill(pt, black); pt.alpha = alpha
                        for (qy in -1..1) for (qx in -1..1) c.drawCircle(qx * sz * 0.42f, qy * sz * 0.42f, max(0.8f, sz * 0.11f), pt)
                    }
                    else -> { // ring
                        stroke(pt, black, sz * 0.36f); pt.alpha = alpha; c.drawCircle(0f, 0f, sz * 0.45f, pt)
                        stroke(pt, col, sz * 0.2f); pt.alpha = alpha; c.drawCircle(0f, 0f, sz * 0.45f, pt)
                    }
                }
                c.restore()
            }
            true
        },
        colors = listOf(col("pink", "Pink", 0xFFFF4F9A), col("teal", "Teal", 0xFF12C2B9), col("yellow", "Yellow", 0xFFFFD60A), col("line", "Outlines", 0xFF141414)),
        blend = ModBlend.OVER, clip = false,
    )

    fx(
        EffectType.VAPOR_GRID_SKIN, "Vaporwave grid skin", S,
        "A pink and cyan perspective grid blended into dark areas.",
        listOf(amount(def = 1f), size("Grid size", 0.4f), f("reach", "Into lights", 0f, 1f, 0.5f), speed("Scroll / loop", -4, 4, 1),
            f("horizon", "Horizon", 0.05f, 0.95f, 0.46f, TrackHint.HEIGHT).down(), f("lines", "Line thickness", 0.3f, 5f, 1f, TrackHint.WIDTH, "×%.2f")),
        recolor {
            if (amt <= 0f) return@recolor null
            val v = k1Vapor(); val pink = col("pink"); val cyan = col("cyan"); val base = col("base")
            PixFn { c, x, y ->
                val px = x + 0.5f; val py = y + 0.5f
                val below = py > v[0]
                var line: Float; var lc: Int
                if (below) {
                    val d = (py - v[0]) / v[1]
                    val z = 1f / (d + 0.18f)
                    val du = z / (v[2] * 3f)
                    val distU = abs(fr((px - v[7]) * du + 0.5f) - 0.5f) / du
                    val dv = 2f * z * z / v[1]
                    val distV = abs(fr(z * 2f + v[4] + 0.5f) - 0.5f) / dv
                    val a = cl(v[3] - distU + 0.5f); val b = cl(v[3] - distV + 0.5f)
                    line = max(a, b); lc = if (b > a) pink else cyan
                } else {
                    // striped sunset sky above the horizon
                    val q = fr((v[0] - py) / v[2] - v[4])
                    line = cl((0.3f - abs(q - 0.5f)) * v[2] * 0.5f) * 0.55f
                    lc = mix(pink, cyan, cl((v[0] - py) / v[1]))
                }
                if (abs(py - v[0]) < v[3]) { line = 1f; lc = pink }
                val dark = 1f - sm(v[6] * 0.6f, v[6] * 0.6f + 0.45f, lum(c))
                val bg = mixRgb(shade1(c, 0.55f), base, 0.6f)
                var out = mixRgb(c, bg, dark)
                out = mixRgb(out, lc, line * (0.35f + 0.65f * dark))
                fin1(c, out)
            }
        },
        colors = listOf(col("pink", "Pink", 0xFFFF3FB4), col("cyan", "Cyan", 0xFF35F0FF), col("base", "Dark areas", 0xFF3A0E63)),
    )

    fx(
        EffectType.BRUTALIST_BLOCK, "Brutalist block", S,
        "Heavy gray concrete-colored blocks with stark shadows.",
        listOf(amount(def = 1f), size("Block size", 0.45f), ang("angle", "Shadow angle", 50f), speed("Sun swings / loop", 0, 4, 1), seed(),
            f("wide", "Block shape", 0.6f, 4f, 1.6f, TrackHint.WIDTH), f("depth", "Shadow length", 0f, 2f, 1f, TrackHint.WIDTH, "×%.2f"), f("rough", "Rough surface", 0f, 3f, 1f, TrackHint.NOISE, "×%.1f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Brutal(); val tint = col("color")
            val bs = v[0]; val bw = v[1]; val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                // block heights, worked out once per block
                val row0 = floor((-oy) / bs).toInt() - 3; val rows = floor((h - oy) / bs).toInt() + 3 - row0
                val col0 = floor((-ox) / bw).toInt() - 3; val cols = floor((w - ox) / bw).toInt() + 5 - col0
                val heights = FloatArray(rows * cols) { -1f }
                fun heightAt(px: Float, py: Float): Float {
                    val row = floor((py - oy) / bs).toInt()
                    val off = hash(row, 3) * bw
                    val c = floor((px - ox + off) / bw).toInt()
                    val k = (row - row0).coerceIn(0, rows - 1) * cols + (c - col0).coerceIn(0, cols - 1)
                    if (heights[k] < 0f) {
                        val s = sample(src, ox - off + (c + 0.5f) * bw, oy + (row + 0.5f) * bs)
                        heights[k] = if (A(s) < 40) 0f else floor(lum(s) * 3.99f) / 3f * 0.8f + hash(c, row, 7) * 0.2f
                    }
                    return heights[k]
                }
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val px = x + 0.5f; val py = y + 0.5f
                    val row = floor((py - oy) / bs).toInt()
                    val inX = fr((px - ox + hash(row, 3) * bw) / bw) * bw
                    val inY = fr((py - oy) / bs) * bs
                    val mine = heightAt(px, py)
                    var g = 0.34f + 0.46f * mine + (noise(px / v[5], py / v[5]) - 0.5f) * 0.16f * v[6]
                    if (hash((px / v[5]).toInt(), (py / v[5]).toInt(), 11) > 0.93f) g -= 0.13f * v[6]
                    // bevel: lit on the sides that face the sun, dark on the others
                    if ((v[2] > 0f && inX < v[5]) || (v[3] > 0f && inY < v[5])) g += 0.16f
                    if ((v[2] > 0f && inX > bw - v[5]) || (v[3] > 0f && inY > bs - v[5])) g -= 0.2f
                    val h1 = heightAt(px - v[2] * 0.5f, py - v[3] * 0.5f); val h2 = heightAt(px - v[2], py - v[3])
                    if (h1 > mine + 0.02f || h2 > mine + 0.12f) g *= 0.42f
                    g *= 1.6f
                    dst[i] = fin1(s, rgb(al, rf(tint) * g, gf(tint) * g, bf(tint) * g))
                }
            }
        },
        colors = listOf(col("color", "Concrete", 0xFF9B978E)),
    )

    fx(
        EffectType.RISO_MISPRINT, "Risograph misprint", S,
        "Layers of ink drifting out of register.",
        listOf(amount(def = 1f), f("drift", "Drift", 0f, 1f, 0.5f), f("grain", "Ink grain", 0f, 1f, 0.6f, TrackHint.NOISE), speed("Drifts / loop", 0, 4, 1), seed(),
            ang("angle", "Drift direction", 0f), f("speck", "Grain size", 0.5f, 6f, 1f, TrackHint.WIDTH, "×%.1f"), f("ink", "Ink amount", 0.3f, 2f, 1f, TrackHint.PLAIN, "×%.2f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Riso(); val inks = intArrayOf(col("pink"), col("blue"), col("yellow")); val pap = col("paper")
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    var r = rf(pap); var g = gf(pap); var b = bf(pap); var al = 0f
                    for (j in 0 until 3) {
                        val s = sample(src, x + 0.5f - v[j * 2], y + 0.5f - v[j * 2 + 1])
                        val a = A(s) / 255f
                        if (a <= 0f) continue
                        al = max(al, a)
                        // pink prints what lacks green, blue what lacks red, yellow what lacks blue
                        var k = 1f - (if (j == 0) gf(s) else if (j == 1) rf(s) else bf(s))
                        k = cl((k * 1.1f + 0.06f) * v[8]) * a
                        val hz = hash(((x + 0.5f) / v[6]).toInt(), ((y + 0.5f) / v[6]).toInt(), j)
                        k *= 1f - v[7] * 0.75f * hz * hz
                        r *= 1f - k * (1f - rf(inks[j])); g *= 1f - k * (1f - gf(inks[j])); b *= 1f - k * (1f - bf(inks[j]))
                    }
                    if (al <= 0f) continue
                    dst[i] = fin1(src[i], rgb((al * 255f + 0.5f).toInt(), r, g, b))
                }
            }
        },
        colors = listOf(col("pink", "Pink ink", 0xFFFF48B0), col("blue", "Blue ink", 0xFF0078BF), col("yellow", "Yellow ink", 0xFFFFE300), col("paper", "Paper", 0xFFF6F1E3)),
        clip = false,
    )

    fx(
        EffectType.POSTER_BLEED, "Letterbox poster border", S,
        "Cut-off crop marks and registration targets at the corners.",
        listOf(amount("Opacity", 1f), size("Margin", 0.45f), speed("Turns / loop", 0, 4, 1),
            ch("bars", "Bars", 0, "Top and bottom", "Left and right", "All around", "None"), b("strip", "Color strip", true), b("target", "Registration marks", true), lineW()),
        draw { c, pt ->
            if (amt <= 0f) return@draw false
            val m = max(4f, (0.06f + 0.09f * p("size")) * ref1)
            val b = bounds
            val al = (amt * 255).toInt()
            val line = max(1f, ref1 * 0.009f)
            val bar = col("bar"); val mark = col("mark")
            fill(pt, bar); pt.alpha = al
            val bars = i("bars")
            if (bars == 0 || bars == 2) {
                c.drawRect(b.left, b.top, b.right, b.top + m, pt)
                c.drawRect(b.left, b.bottom - m, b.right, b.bottom, pt)
            }
            if (bars == 1) {
                c.drawRect(b.left, b.top, b.left + m, b.bottom, pt)
                c.drawRect(b.right - m, b.top, b.right, b.bottom, pt)
            }
            if (bars == 2) {
                c.drawRect(b.left, b.top + m, b.left + m, b.bottom - m, pt)
                c.drawRect(b.right - m, b.top + m, b.right, b.bottom - m, pt)
            }
            // the printer's color strip in the bottom bar
            val strip = intArrayOf(0xFF00AEEF.toInt(), 0xFFEC008C.toInt(), 0xFFFFF200.toInt(), 0xFF808080.toInt(), 0xFFFFFFFF.toInt())
            val cw = m * 0.6f
            val turn = if (sp == 0) 0 else step(5 * n)
            if (i("strip") == 1) for (k in 0 until 5) {
                fill(pt, strip[(k + turn) % 5]); pt.alpha = al
                val x = b.centerX() + (k - 2.5f) * cw
                c.drawRect(x, b.bottom - m * 0.8f, x + cw, b.bottom - m * 0.2f, pt)
            }
            stroke(pt, mark, line * 0.7f); pt.alpha = (al * 0.7f).toInt()
            c.drawRect(b.left + m, b.top + m, b.right - m, b.bottom - m, pt)
            // crop marks: two cut lines per corner, crossing the edge
            for (k in 0 until 4) {
                val right = k % 2 == 1; val down = k >= 2
                val ex = if (right) b.right else b.left; val ey = if (down) b.bottom else b.top
                val sx = if (right) -1f else 1f; val sy = if (down) -1f else 1f
                val ix = ex + sx * m; val iy = ey + sy * m
                for (pass in 0..1) {
                    stroke(pt, if (pass == 0) bar else mark, line * (if (pass == 0) 2.6f else 1.1f)); pt.alpha = al
                    c.drawLine(ex - sx * m * 0.8f, iy, ex + sx * m * 0.55f, iy, pt)
                    c.drawLine(ix, ey - sy * m * 0.8f, ix, ey + sy * m * 0.55f, pt)
                }
                if (i("target") == 0) continue
                // registration target
                val tx = ex - sx * m * 0.65f; val ty = ey - sy * m * 0.65f
                val r = m * 0.34f
                c.save(); c.translate(tx, ty); c.rotate(90f * sp * t * sx * sy)
                for (pass in 0..1) {
                    stroke(pt, if (pass == 0) bar else mark, line * (if (pass == 0) 2.6f else 1.1f)); pt.alpha = al
                    c.drawCircle(0f, 0f, r, pt)
                    c.drawLine(-r * 1.6f, 0f, r * 1.6f, 0f, pt); c.drawLine(0f, -r * 1.6f, 0f, r * 1.6f, pt)
                }
                fill(pt, mark); pt.alpha = al
                c.drawArc(RectF(-r * 0.55f, -r * 0.55f, r * 0.55f, r * 0.55f), 0f, 90f, true, pt)
                c.drawArc(RectF(-r * 0.55f, -r * 0.55f, r * 0.55f, r * 0.55f), 180f, 90f, true, pt)
                c.restore()
            }
            true
        },
        colors = listOf(col("bar", "Bars", 0xFF101014), col("mark", "Marks", 0xFFF4F1E8)),
        blend = ModBlend.OVER, clip = false,
    )

    fx(
        EffectType.ISO_CUBES, "Isometric cubes", S,
        "The image rebuilt from small isometric cubes of different heights.",
        listOf(amount(def = 1f), size("Cube size", 0.45f), f("height", "Height", 0f, 1f, 0.7f), speed("Waves / loop", -4, 4, 1),
            f("light", "Height from brightness", 0f, 1f, 0.65f), ch("wave", "Waves run", 0, "Diagonally", "Sideways", "Up", "Out from the middle")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Iso()
            val r = v[0]; val colW = r * 1.732f; val rowH = r * 1.5f; val way = i("wave")
            val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val px = x + 0.5f - ox; val py = y + 0.5f - oy
                    val j0 = floor(py / rowH + 0.5f).toInt()
                    var out = 0
                    // front rows first: the first cube that covers the pixel wins
                    var j = j0 + 2
                    while (j >= j0 - 1 && out == 0) {
                        val shift = if (j and 1 == 0) 0f else 0.5f
                        val k0 = floor(px / colW - shift + 0.5f).toInt()
                        for (k in k0 - 1..k0 + 1) {
                            val hx = (k + shift) * colW
                            val dx = px - hx
                            if (abs(dx) > colW * 0.5f) continue
                            val hy = j * rowH
                            val s = sample(src, ox + hx, oy + hy)
                            if (A(s) < 100) continue
                            val wave = 0.5f + 0.5f * sin(TAU * (v[2] - when (way) {
                                1 -> (k + shift) * 0.16f
                                2 -> -j * 0.16f
                                3 -> sqrt(hx * hx + hy * hy) / colW * 0.16f
                                else -> (k + shift + j) * 0.11f
                            }))
                            val lift = v[1] * (lum(s) * v[4] + wave * v[5])
                            val dy = py - (hy - lift)
                            val half = r - abs(dx) * 0.577f
                            if (dy < -half || dy > half + lift) continue
                            val top = dy < -abs(dx) * 0.577f
                            var k1 = if (top) 1.18f else if (dx < 0f) 0.78f else 0.5f
                            var add = if (top) 0.07f else 0f
                            if (dy + half < 1f || (top && -abs(dx) * 0.577f - dy < 0.8f)) add += 0.18f
                            if (!top && abs(dx) < 0.6f) { k1 = 0.95f }
                            out = withA(shade1(s, k1, add), 255)
                            break
                        }
                        j--
                    }
                    val s = src[i]
                    if (out == 0 && A(s) == 0) continue
                    dst[i] = fin1(s, out)
                }
            }
        },
        clip = false,
    )

    fx(
        EffectType.PIXEL_ISO, "Pixel isometric", S,
        "Isometric tile blocks colored by the image.",
        listOf(amount(def = 1f), size("Tile size", 0.45f), speed("Shimmers / loop", 0, 4, 1), seed(),
            f("side", "Block height", 0f, 2.5f, 1f, TrackHint.HEIGHT, "×%.2f"), n("tones", "Color steps", 1, 12, 4, TrackHint.PLAIN), ch("run", "Shimmer runs", 0, "Down", "Up", "Sideways", "At random")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1PixelIso()
            val tw = v[0]; val px0 = v[1]; val th = tw * 0.5f; val top = v[4]; val tones = v[5]; val run = v[6].toInt()
            val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s0 = src[i]; val al = A(s0); if (al == 0) continue
                    // snapped to art pixels for the staircase edges
                    val px = (floor((x - ox) / px0) + 0.5f) * px0
                    val py = (floor((y - oy) / px0) + 0.5f) * px0
                    val a = px / tw + py / th; val b = -px / tw + py / th
                    val i0 = floor(a); val j0 = floor(b)
                    val fa = a - i0; val fb = b - j0
                    val mx = (i0 - j0) * tw * 0.5f; val my = (i0 + j0 + 1f) * th * 0.5f
                    var c = sample(src, ox + mx, oy + my); if (A(c) < 100) c = s0
                    c = rgb(255, floor(rf(c) * tones + 0.5f) / tones, floor(gf(c) * tones + 0.5f) / tones, floor(bf(c) * tones + 0.5f) / tones)
                    var k = if ((i0.toInt() + j0.toInt()) and 1 == 0) 1.04f else 0.94f
                    var add = 0f
                    val wave = if (run == 3) fr(hash(i0.toInt(), j0.toInt()) - v[2]) else fr((if (run == 1) -(i0 + j0) else if (run == 2) i0 - j0 else i0 + j0) * 0.09f - v[2] + hash(i0.toInt(), j0.toInt()) * 0.12f)
                    if (wave < 0.14f) add += 0.14f
                    if (fa > top) { k = 0.45f; add = 0f } else if (fb > top) { k = 0.68f; add = 0f }
                    else if (fa < 0.12f || fb < 0.12f) add += 0.22f
                    dst[i] = fin1(s0, withA(shade1(c, k, add), al))
                }
            }
        },
    )

    fx(
        EffectType.VOXEL_TOWERS, "Voxel towers", S,
        "Columns of height proportional to brightness.",
        listOf(amount(def = 1f), size("Column size", 0.4f), f("height", "Tower height", 0f, 1f, 0.7f), speed("Waves / loop", -4, 4, 1), seed(),
            f("sway", "Wave strength", 0f, 1f, 0.22f), ch("wave", "Waves run", 0, "Diagonally", "Sideways", "To the front", "Each on its own"), f("windows", "Lit windows", 0f, 1f, 0.4f)),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Voxel()
            val cw = v[0]; val rd = v[1]; val hm = v[2]; val way = v[8].toInt()
            val ox = bounds.centerX(); val oy = bounds.centerY()
            val reach = ceil(hm / rd).toInt() + 1
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x
                    val px = x + 0.5f - ox; val py = y + 0.5f - oy
                    val ci = floor(px / cw).toInt()
                    val fx0 = px / cw - ci
                    val j0 = floor(py / rd).toInt()
                    var out = 0
                    var j = j0 + reach
                    while (j >= j0) {
                        val s = sample(src, ox + (ci + 0.5f) * cw, oy + (j + 0.5f) * rd)
                        if (A(s) >= 100) {
                            val base = (j + 1) * rd
                            val hh = hm * lum(s) * (v[6] + v[5] * sin(TAU * (when (way) {
                                1 -> v[3] - ci * 0.13f
                                2 -> v[3] - j * 0.13f
                                3 -> v[3] + hash(ci, j, 21)
                                else -> v[3] - ci * 0.09f - j * 0.13f
                            })))
                            val roof = base - hh
                            if (py < base && py >= roof - rd) {
                                if (py < roof) {
                                    out = withA(shade1(s, 1.15f, if (py - (roof - rd) < 1f) 0.3f else 0.08f), 255)
                                } else {
                                    var k = if (fx0 > 0.7f) 0.42f else 0.68f
                                    var add = 0f
                                    // lit windows on the front
                                    val row = floor((py - roof) / max(2f, cw * 0.42f)).toInt()
                                    val wy = fr((py - roof) / max(2f, cw * 0.42f))
                                    if (cw >= 5f && fx0 > 0.18f && fx0 < 0.55f && wy > 0.35f && wy < 0.75f && base - py > 1f && hash(ci, j, row) < v[7]) { k = 1.1f; add = 0.25f }
                                    out = withA(shade1(s, k, add), 255)
                                }
                                if (fx0 * cw < 0.8f) out = shade1(out, 0.6f)
                                break
                            }
                        }
                        j--
                    }
                    val s = src[i]
                    if (out == 0 && A(s) == 0) continue
                    dst[i] = fin1(s, out)
                }
            }
        },
        clip = false,
    )

    fx(
        EffectType.BARCODE_ART, "Bar code art", S,
        "The image as vertical bars whose width follows brightness.",
        listOf(amount(def = 1f), size("Bar spacing", 0.35f), speed("Scans / loop", 0, 4, 1), seed(),
            ang("angle", "Bar angle", 0f), f("wide", "Bar thickness", 0.3f, 2.5f, 1f, TrackHint.WIDTH, "×%.2f"), f("beam", "Scanner thickness", 0.3f, 8f, 1f, TrackHint.WIDTH, "×%.1f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Bar(); val ink = col("ink"); val pap = col("paper"); val laser = col("laser")
            val pitch = v[0]; val ox = bounds.centerX(); val oy = bounds.centerY(); val tn = Turn1(p("angle"))
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val ay = if (tn.on) tn.y(x + 0.5f - ox, y + 0.5f - oy) else 0f
                    val gx = tn.x(x + 0.5f - ox, y + 0.5f - oy) / pitch
                    val ci = floor(gx).toInt()
                    var c = if (tn.on) sample(src, ox + tn.bx((ci + 0.5f) * pitch, ay), oy + tn.by((ci + 0.5f) * pitch, ay)) else sample(src, ox + (ci + 0.5f) * pitch, y + 0.5f); if (A(c) < 100) c = s
                    val dark = cl((1f - lum(c)) * 1.15f)
                    val wid = pitch * (0.14f + 0.8f * dark) * (0.65f + 0.35f * hash(ci, 2)) * v[6]
                    var cover = cl(wid * 0.5f - abs(gx - ci - 0.5f) * pitch + 0.5f)
                    if (hash(ci, 8) < 0.08f) cover = cl(pitch * 0.45f - abs(gx - ci - 0.5f) * pitch + 0.5f)
                    var out = mixRgb(pap, ink, cover)
                    if (sp != 0) {
                        val d = abs(if (tn.on) ay + oy - v[1] else y + 0.5f - v[1]) / v[2]
                        if (d < 4f) out = mixRgb(out, laser, if (d < 0.7f) 1f else (1f - d / 4f) * 0.6f)
                    }
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("ink", "Bars", 0xFF0C0C10), col("paper", "Paper", 0xFFFDFCF6), col("laser", "Scanner", 0xFFFF1E2D)),
    )

    fx(
        EffectType.QR_MOSAIC, "Qr mosaic", S,
        "Black and white squares in a QR-code-like pattern.",
        listOf(amount(def = 1f), size("Square size", 0.35f), f("noise", "Scramble", 0f, 1f, 0.4f, TrackHint.NOISE), speed("Flickers / loop", 0, 6, 1), seed(),
            f("level", "Dark below", 0.1f, 1.1f, 0.62f), ch("dots", "Shape", 0, "Squares", "Dots", "Diamonds"), b("corners", "Corner squares", true)),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Qr(); val ink = col("ink"); val pap = col("paper")
            val m = v[0]; val cols = v[1].toInt(); val rows = v[2].toInt(); val st = v[3].toInt(); val dots = v[9].toInt(); val corners = if (v[10] > 0.5f) 3 else 0
            val half = if (min(cols, rows) >= 24) 3 else if (min(cols, rows) >= 15) 2 else 1
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val qx = floor((x + 0.5f - v[4]) / m).toInt(); val qy = floor((y + 0.5f - v[5]) / m).toInt()
                    var c = sample(src, v[4] + (qx + 0.5f) * m, v[5] + (qy + 0.5f) * m); if (A(c) < 100) c = s
                    // a few squares change each step
                    val st1 = if (hash(qx, qy, 1) < 0.12f) st else 0
                    var black = lum(c) + (hash(qx, qy, 3 + st1 * 7) - 0.5f) * (0.35f + v[6] * 1.4f) < v[8]
                    var sharp = false
                    // the three finder squares
                    for (k in 0 until corners) {
                        val fx0 = if (k == 1) cols - 1 - half - 1 else half + 1
                        val fy0 = if (k == 2) rows - 1 - half - 1 else half + 1
                        val d = max(abs(qx - fx0), abs(qy - fy0))
                        if (d <= half + 1) { black = d == half || (d <= half - 2) || (half == 1 && d == 0); sharp = true }
                    }
                    var out = if (black) ink else pap
                    if (black && dots > 0 && !sharp) {
                        val dx = abs(x + 0.5f - v[4] - (qx + 0.5f) * m); val dy = abs(y + 0.5f - v[5] - (qy + 0.5f) * m)
                        out = mixRgb(pap, ink, cl(m * 0.5f - (if (dots == 1) sqrt(dx * dx + dy * dy) else dx + dy) + 0.5f))
                    }
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("ink", "Dark", 0xFF0E0E12), col("paper", "Light", 0xFFFFFFFF)),
    )

    fx(
        EffectType.CIRCUIT_SKIN, "Circuit board skin", S,
        "Traces and solder pads drawn from the image's edges.",
        listOf(amount(def = 1f), size("Trace spacing", 0.4f), speed("Pulses / loop", -4, 4, 1), seed(),
            f("trace", "Trace width", 0.4f, 5f, 1f, TrackHint.WIDTH, "×%.2f"), f("pads", "Solder pads", 0f, 1f, 0.28f), f("edges", "Traced edges", 0f, 1f, 1f)),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Circuit(); val board = col("board"); val copper = col("copper"); val glow = col("pulse")
            val pitch = v[0]; val tw = v[1]; val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                val E = Px.edges(Px.lums(src, true), w, h)
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val px = x + 0.5f - ox; val py = y + 0.5f - oy
                    val ci = floor(px / pitch).toInt(); val cj = floor(py / pitch).toInt()
                    val dx = px - (ci + 0.5f) * pitch; val dy = py - (cj + 0.5f) * pitch
                    val kind = (hash(ci, cj, 1) * 6f).toInt()
                    val hor = abs(dy); val ver = abs(dx)
                    var d = 1e6f
                    when (kind) {
                        0 -> d = hor
                        1 -> d = ver
                        2 -> d = min(if (dx < 0f) hor else 1e6f, if (dy < 0f) ver else 1e6f)
                        3 -> d = min(if (dx >= 0f) hor else 1e6f, if (dy >= 0f) ver else 1e6f)
                        4 -> d = if (abs(dx) + abs(dy) <= pitch * 0.72f) abs(dx - dy) * 0.707f else 1e6f
                    }
                    var out = mixRgb(board, shade1(s, 0.55f), 0.3f)
                    out = shade1(withA(out, 255), 0.75f + 0.5f * lum(s))
                    val phase = fr((px + py) / (pitch * 5f) - v[2] + hash(ci, cj, 2) * 0.15f)
                    val pulse = if (phase < 0.22f && sp != 0) 1f - phase / 0.22f else 0f
                    var t1 = cl(tw * 0.5f - d + 0.5f)
                    if (t1 > 0f) out = mixRgb(out, mix(shade1(copper, 0.8f), glow, pulse), t1)
                    val e = sm(0.45f, 0.8f, E[i]) * v[5]
                    if (e > 0f) out = mixRgb(out, mix(copper, glow, pulse * 0.6f), e)
                    // solder pads
                    val sc = sample(src, ox + (ci + 0.5f) * pitch, oy + (cj + 0.5f) * pitch)
                    if (hash(ci, cj, 5) < v[4] && A(sc) > 100) {
                        val r = sqrt(dx * dx + dy * dy)
                        t1 = cl(pitch * 0.27f - r + 0.5f)
                        if (t1 > 0f) out = mixRgb(out, mix(0xFFE8E4C8.toInt(), glow, pulse), t1)
                        t1 = cl(pitch * 0.1f - r + 0.5f)
                        if (t1 > 0f) out = mixRgb(out, 0xFF10140E.toInt(), t1)
                    }
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("board", "Board", 0xFF0E5A3A), col("copper", "Copper", 0xFFE0A84A), col("pulse", "Signal", 0xFF9CFFE8)),
    )

    fx(
        EffectType.BLUEPRINT_NOTES, "Blueprint annotated", S,
        "Dimension lines and callouts over a blue technical drawing.",
        listOf(amount(def = 1f), size("Grid size", 0.4f), speed("Dash marches / loop", 0, 6, 1),
            ch("paperGrid", "Paper", 0, "Grid", "Dots", "Plain"), b("sizes", "Dimension lines", true), b("callout", "Callout circle", true), lineW()),
        draw { c, pt ->
            if (amt <= 0f) return@draw false
            val src = fx.readPixels(ctx.layer)
            val paper = col("paper"); val ink = col("ink")
            val grid = max(5f, (0.05f + 0.1f * p("size")) * ref1); val paperGrid = i("paperGrid")
            val E = Px.edges(Px.lums(src, true), w, h)
            val out = IntArray(w * h)
            val ox = bounds.centerX(); val oy = bounds.centerY()
            for (y in 0 until h) for (x in 0 until w) {
                val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                val gx = abs(fr((x + 0.5f - ox) / grid + 0.5f) - 0.5f) * grid
                val gy = abs(fr((y + 0.5f - oy) / grid + 0.5f) - 0.5f) * grid
                var v = mixRgb(paper, ink, 0.12f * lum(s))
                val rule = when (paperGrid) {
                    0 -> max(cl(1f - gx), cl(1f - gy)) * 0.25f
                    1 -> cl(1.8f - sqrt(gx * gx + gy * gy)) * 0.5f
                    else -> 0f
                }
                v = mixRgb(v, ink, rule)
                v = mixRgb(v, ink, sm(0.25f, 0.9f, E[i]))
                out[i] = mix(s, withA(v, al), amt)
            }
            c.drawBitmap(Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888), 0f, 0f, null)
            val al = (amt * 255).toInt()
            val line = max(1f, ref1 * 0.008f)
            val off = max(4f, ref1 * 0.07f)
            val text = max(7f, ref1 * 0.075f)
            val b = bounds
            fun both(x0: Float, y0: Float, x1: Float, y1: Float) {
                stroke(pt, paper, line * 2.8f); pt.alpha = al; c.drawLine(x0, y0, x1, y1, pt)
                stroke(pt, ink, line); pt.alpha = al; c.drawLine(x0, y0, x1, y1, pt)
            }
            fun tip(x: Float, y: Float) = both(x - off * 0.22f, y + off * 0.22f, x + off * 0.22f, y - off * 0.22f)
            // width under, height at the left
            val dy = b.bottom + off; val dx = b.left - off
            val sizes = i("sizes") == 1; val callout = i("callout") == 1
            if (sizes) {
            both(b.left, dy, b.right, dy); both(b.left, b.bottom, b.left, dy + off * 0.4f); both(b.right, b.bottom, b.right, dy + off * 0.4f); tip(b.left, dy); tip(b.right, dy)
            both(dx, b.top, dx, b.bottom); both(dx - off * 0.4f, b.top, b.left, b.top); both(dx - off * 0.4f, b.bottom, b.left, b.bottom); tip(dx, b.top); tip(dx, b.bottom)
            }
            // dashed center lines that march
            val dash = max(3f, ref1 * 0.05f)
            val shift = fr(sp * t) * dash * 2f
            var q = -dash * 2f + shift
            while (q < b.width() + off) {
                val a0 = b.left - off * 0.5f + max(0f, q); val a1 = b.left - off * 0.5f + min(b.width() + off, q + dash * 1.2f)
                if (a1 > a0) both(a0, b.centerY(), a1, b.centerY())
                q += dash * 2f
            }
            // a callout circle with a leader
            val qx = b.left + b.width() * 0.68f; val qy = b.top + b.height() * 0.32f
            val r = b.width() * 0.13f
            if (callout) for (pass in 0..1) {
                stroke(pt, if (pass == 0) paper else ink, line * (if (pass == 0) 2.8f else 1f)); pt.alpha = al
                c.drawCircle(qx, qy, r, pt)
            }
            val lx = b.right + off * 0.5f; val ly = b.top - off * 0.5f
            if (callout) { both(qx + r * 0.7f, qy - r * 0.7f, lx, ly); both(lx, ly, lx + off * 1.4f, ly)
            text(c, pt, "R" + (b.width() * 0.13f / ref1 * 100f).roundToInt(), lx + off * 0.8f, ly - text * 0.7f, text, ink, paper, mono = true) }
            if (!sizes) return@draw true
            text(c, pt, "" + (b.width() / ref1 * 200f).roundToInt(), b.centerX(), dy + text * 0.75f, text, ink, paper, mono = true)
            c.save(); c.rotate(-90f, dx - text * 0.7f, b.centerY())
            text(c, pt, "" + (b.height() / ref1 * 200f).roundToInt(), dx - text * 0.7f, b.centerY(), text, ink, paper, mono = true)
            c.restore()
            true
        },
        colors = listOf(col("paper", "Blueprint", 0xFF1D55A8), col("ink", "Lines", 0xFFEAF4FF)),
        clip = false,
    )

    fx(
        EffectType.TOPO_MAP, "Topographic map", S,
        "Brightness as elevation, drawn with labeled contour lines.",
        listOf(amount(def = 1f), n("levels", "Contours", 5, 30, 14, TrackHint.PLAIN), speed("Ground swells / loop", 0, 4, 1), seed(),
            f("ground", "Rolling ground", 0f, 1f, 0.3f, TrackHint.NOISE), f("lines", "Line thickness", 0.3f, 5f, 1f, TrackHint.WIDTH, "×%.2f"),
            n("major", "Bold line every", 2, 10, 5, TrackHint.PLAIN), b("labels", "Height numbers", true)),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Topo(); val low = col("low"); val mid = col("mid"); val high = col("high"); val ink = col("ink")
            val r = v[0].toInt(); val lv = v[1]; val lab = v[4]; val ds = v[5]; val mj = v[9].toInt(); val labels = v[11] > 0.5f
            val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                val L = Px.blur(Px.lums(src), w, h, r)
                fun heightAt(x: Float, y: Float): Float {
                    val xi = x.toInt().coerceIn(0, w - 1); val yi = y.toInt().coerceIn(0, h - 1)
                    return L[yi * w + xi] * 0.75f + noise((x - ox) / v[7] + v[2], (y - oy) / v[7] + v[3], 3) * v[8]
                }
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val px = x + 0.5f; val py = y + 0.5f
                    val e = heightAt(px, py)
                    val q = e * lv
                    val gx = (heightAt(px + 1f, py) - heightAt(px - 1f, py)) * 0.5f * lv
                    val gy = (heightAt(px, py + 1f) - heightAt(px, py - 1f)) * 0.5f * lv
                    val grad = max(0.04f, sqrt(gx * gx + gy * gy))
                    val level = floor(q + 0.5f)
                    val major = level.toInt() % mj == 0
                    val dist = abs(q - level) / grad
                    var out = grad3(cl(floor(q) / lv), low, mid, high)
                    out = mixRgb(out, ink, cl((if (major) 1.2f else 0.55f) * v[10] - dist + 0.5f) * (if (major) 0.95f else 0.7f))
                    // elevation labels where an index contour passes
                    val ci = floor((px - ox) / lab); val cj = floor((py - oy) / lab)
                    val mx = ox + (ci + 0.5f) * lab; val my = oy + (cj + 0.5f) * lab
                    val bx = (px - mx) / ds + 5.5f; val by = (py - my) / ds + 2.5f
                    if (labels && bx >= -1f && bx < 12f && by >= -1f && by < 6f) {
                        val mq = heightAt(mx, my) * lv
                        val near = floor(mq / mj + 0.5f) * mj
                        if (abs(mq - near) < 1.3f && near > 0f) {
                            out = mixRgb(high, mid, 0.25f)
                            val value = (near * 20f).toInt() % 1000
                            val col = floor(bx).toInt(); val row = floor(by).toInt()
                            if (col >= 0 && col < 11) {
                                val which = col / 4
                                val d = if (which == 0) value / 100 else if (which == 1) value / 10 % 10 else value % 10
                                if (digit1(d, col % 4, row)) out = ink
                            }
                        }
                    }
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("low", "Lowland", 0xFF7FB069), col("mid", "Hills", 0xFFE6C27A), col("high", "Peaks", 0xFFFDF6E3), col("ink", "Lines", 0xFF5A3A1E)),
    )

    fx(
        EffectType.SHEET_MUSIC, "Sheet music lines", S,
        "Five-line staves with note heads placed on bright spots.",
        listOf(amount(def = 1f), size("Staff size", 0.45f), f("notes", "Fewer notes", 0f, 1f, 0.45f), speed("Playthroughs / loop", 0, 4, 1), seed(),
            f("lines", "Staff line thickness", 0f, 4f, 1f, TrackHint.WIDTH, "×%.2f"), n("bar", "Notes in a bar", 1, 8, 4, TrackHint.PLAIN),
            ch("heads", "Note heads", 0, "Filled", "Open", "Diamonds", "Crosses"), b("stems", "Stems", true)),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Sheet(); val pap = col("paper"); val ink = col("ink"); val hot = col("play")
            val ls = v[0]; val sw = v[1]; val block = ls * 8f; val bar = v[7].toInt(); val heads = v[8].toInt(); val stems = v[9] > 0.5f
            val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val px = x + 0.5f - ox; val py = y + 0.5f - oy
                    val k = floor(py / block); val inY = py - k * block
                    var out = mixRgb(pap, s, 0.16f)
                    var line = 0f
                    for (q in 0 until 5) line = max(line, cl(max(0.5f, ls * 0.11f) * v[6] - abs(inY - (2f + q) * ls) + 0.5f))
                    out = mixRgb(out, ink, (if (v[6] <= 0f) 0f else line) * 0.75f)
                    val si = floor(px / sw)
                    // a bar line every few notes
                    if (si.toInt() % bar == 0 && px - si * sw < 1f && inY >= 2f * ls && inY <= 6f * ls) out = mixRgb(out, ink, 0.8f)
                    var best = -1; var bl = v[3]
                    val nx = (si + 0.5f) * sw
                    for (q in 0 until 9) {
                        val c = sample(src, ox + nx, oy + k * block + (2f + q * 0.5f) * ls)
                        val l = lum(c) * A(c) / 255f + (hash(si.toInt(), k.toInt(), q) - 0.5f) * 0.12f
                        if (A(c) > 100 && l > bl) { bl = l; best = q }
                    }
                    if (best >= 0) {
                        val near = cl(1f - abs(ox + nx - v[2]) / sw)
                        val ny = (2f + best * 0.5f) * ls
                        val grow = 1f + near * 0.3f
                        val ex = (px - nx) / (ls * 0.78f * grow); val ey = (inY - ny + (px - nx) * 0.25f) / (ls * 0.55f * grow)
                        val hr = sqrt(ex * ex + ey * ey)
                        var cover = cl(when (heads) {
                            1 -> 0.24f - abs(hr - 0.76f)
                            2 -> 1f - abs(ex) - abs(ey)
                            3 -> if (hr > 1.1f) -1f else 0.2f - min(abs(ex - ey), abs(ex + ey)) * 0.7f
                            else -> 1f - hr
                        } * ls * 0.55f + 0.5f)
                        val up = best >= 4
                        val stemX = nx + (if (up) ls * 0.68f else -ls * 0.68f)
                        if (stems && abs(px - stemX) < max(0.6f, ls * 0.14f) && (if (up) inY <= ny && inY >= ny - ls * 3f else inY >= ny && inY <= ny + ls * 3f)) cover = 1f
                        out = mixRgb(out, mix(ink, hot, near), cover)
                    }
                    if (abs(x + 0.5f - v[2]) < max(0.7f, ls * 0.2f)) out = mixRgb(out, hot, 0.6f)
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("paper", "Paper", 0xFFFBF5E4), col("ink", "Ink", 0xFF1A1512), col("play", "Playing", 0xFFE8483F)),
    )

    fx(
        EffectType.SEISMOGRAPH, "Seismograph trace", S,
        "Scrolling jagged lines with amplitude from brightness.",
        listOf(amount(def = 1f), size("Line spacing", 0.4f), speed("Scrolls / loop", -4, 4, 1), seed(),
            ang("angle", "Paper angle", 0f), f("swing", "Pen swing", 0f, 2f, 1f, TrackHint.HEIGHT, "×%.2f"), f("pen", "Pen thickness", 0.4f, 4f, 1f, TrackHint.WIDTH, "×%.2f")),
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Seis(); val pap = col("paper"); val ink = col("ink"); val rule = col("grid")
            val tn = Turn1(p("angle"))
            val gap = v[0]; val sx = v[1]; val ox = bounds.centerX(); val oy = bounds.centerY()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; val al = A(s); if (al == 0) continue
                    val px = tn.x(x + 0.5f - ox, y + 0.5f - oy); val py = tn.y(x + 0.5f - ox, y + 0.5f - oy)
                    val q = gap * 0.5f
                    val gx = abs(fr(px / q + 0.5f) - 0.5f) * q; val gy = abs(fr(py / q + 0.5f) - 0.5f) * q
                    var out = mixRgb(pap, rule, max(cl(1f - gx), cl(1f - gy)) * 0.55f)
                    val k0 = floor(py / gap).toInt()
                    var cover = 0f
                    for (k in k0 - 1..k0 + 1) {
                        val base = (k + 0.5f) * gap
                        val c = if (tn.on) sample(src, ox + tn.bx(px, base), oy + tn.by(px, base)) else sample(src, x + 0.5f, oy + base)
                        val amp = gap * (0.06f + 1.05f * (lum(c) * A(c) / 255f)) * v[5]
                        val at0 = px / sx + v[2]
                        val n0 = floor(at0).toInt(); val f = at0 - n0
                        val m0 = ((n0 % 32) + 32) % 32
                        val a0 = (hash(k, m0) * 2f - 1f) * (if (m0 % 2 == 0) 1f else 0.4f)
                        val m1 = (m0 + 1) % 32
                        val a1 = (hash(k, m1) * 2f - 1f) * (if (m1 % 2 == 0) 1f else 0.4f)
                        val line = base + amp * lerp(a0, a1, f)
                        val slope = amp * (a1 - a0) / sx
                        val d = abs(py - line) / sqrt(1f + slope * slope)
                        cover = max(cover, cl(v[4] - d + 0.5f))
                    }
                    out = mixRgb(out, ink, cover)
                    dst[i] = fin1(s, withA(out, al))
                }
            }
        },
        colors = listOf(col("paper", "Chart paper", 0xFFF3F1E2), col("ink", "Pen", 0xFF14203C), col("grid", "Ruling", 0xFFE4765E)),
    )

    fx(
        EffectType.THERMAL_CAMERA_PAL, "Thermal camera palette", S,
        "Rainbow thermal-imaging palette with crosshair readout.",
        listOf(amount(def = 1f), speed("Sight sweeps / loop", 0, 4, 1), seed(),
            ch("palette", "Palette", 0, "Rainbow", "Iron", "White hot", "Black hot", "Green"), b("sight", "Crosshair", true), b("scale", "Scale bar", true)),
        // (the picture is only recolored; what is written over it is there outside the shape too, unless Shape only is on)
        pass {
            if (amt <= 0f) return@pass null
            val v = k1Thermal(); val pal = thermal1(); val aim = v[8] > 0.5f; val scale = v[9] > 0.5f
            val temp = v[4].toInt(); val ds = v[5]; val rr = v[2]; val lineW = v[3]
            val barL = bounds.right - bounds.width() * 0.13f; val barR = bounds.right - bounds.width() * 0.07f
            val barT = bounds.top + bounds.height() * 0.24f; val barB = bounds.bottom - bounds.height() * 0.24f
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val c = src[i]; val a = A(c) / 255f
                    val px = x + 0.5f; val py = y + 0.5f
                    // the mark over the picture and how much it covers
                    var mark = -1; var cover = 0f
                    if (scale && px >= barL - lineW && px <= barR + lineW && py >= barT - lineW && py <= barB + lineW) {
                        mark = if (px < barL || px > barR || py < barT || py > barB) -1 else thermal(pal, (barB - py) / max(1f, barB - barT))
                        cover = 1f
                    }
                    if (aim) {
                        val dx = px - v[0]; val dy = py - v[1]
                        // the readout: three digits with a decimal point, on a dark tag
                        val tx = dx / ds + 6.5f; val ty = (py - (v[1] + rr * 1.4f)) / ds
                        if (tx >= -1f && tx < 14f && ty >= -1f && ty < 6f) {
                            mark = mixRgb(mark, 0xFF000000.toInt(), if (cover > 0f) 0.65f else 1f); cover = max(cover, 0.65f)
                            val col = floor(tx).toInt(); val row = floor(ty).toInt()
                            val on = when {
                                col < 0 -> false
                                col < 3 -> digit1(temp / 100, col, row)
                                col in 4..6 -> digit1(temp / 10 % 10, col - 4, row)
                                col == 8 -> row == 4
                                col in 10..12 -> digit1(temp % 10, col - 10, row)
                                else -> false
                            }
                            if (on) { mark = -1; cover = 1f }
                        }
                        val d = sqrt(dx * dx + dy * dy)
                        if (abs(d - rr * 0.62f) < lineW || (abs(dx) < lineW * 0.7f && abs(dy) > rr * 0.3f && abs(dy) < rr * 1.2f) ||
                            (abs(dy) < lineW * 0.7f && abs(dx) > rr * 0.3f && abs(dx) < rr * 1.2f)) { mark = -1; cover = 1f }
                    }
                    if (a <= 0f && cover <= 0f) continue
                    val o = if (a <= 0f) 0 else thermal(pal, lum(c) * 1.05f - 0.02f + 0.015f * sin(TAU * (v[7] * 2f + py / max(2f, rr))))
                    // mark over the recolored picture, that over the picture by the strength (premultiplied)
                    val under = a * (1f - cover); val al = under + cover
                    val k = cl(amt); val end = a * (1f - k) + al * k
                    if (end <= 0f) continue
                    fun ch(s: Int): Int = (((c shr s and 255) * a * (1f - k) + ((o shr s and 255) * under + (mark shr s and 255) * cover) * k) / end + 0.5f).toInt().coerceIn(0, 255)
                    dst[i] = ((end * 255f + 0.5f).toInt().coerceIn(0, 255) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
                }
            }
        },
        clip = false,
    )
}
