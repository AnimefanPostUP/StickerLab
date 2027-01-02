package com.subspace.stickerlab.anim

import kotlin.math.atan2
import com.subspace.stickerlab.data.ParamPick
import com.subspace.stickerlab.data.ShapePicks
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import com.subspace.stickerlab.data.Effect
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// ---- Halftone --------------------------------------------------------------------------------------

/** The coverage of a halftone line drawn as trail [t]: [s] cells from its middle, [along] textures along it, wider the darker. */
private fun onTrail(t: FloatArray, dark: Float, s: Float, along: Float, wide: Float) =
    ShapeField.trailAt(t, along, s / minOf(dark.coerceAtLeast(0f) * 0.9f * wide, 0.5f).coerceAtLeast(1e-3f))

fun Effects.halftone(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val cs = 3f + m.p("size") * 0.05f * ctx.unit
    val kind = m.i("kind")
    val keep = m.p("color") > 0.5f
    val ink = m.c("ink"); val paper = m.c("paper")
    val baseAng = m.p("angle") + 360f * m.i("speed") * ctx.t
    val cx = ctx.center.x; val cy = ctx.center.y
    val grid = m.i("grid")
    // cells wider or higher than they are; the dots in them as they were
    val gx = m.p(ShapePicks.GRID_X).coerceAtLeast(0.05f); val gy = m.p(ShapePicks.GRID_Y).coerceAtLeast(0.05f)
    // kinds 3..10 are the cell shapes, 11 wavy lines, 12 concentric circles
    val shape = if (kind in 3..10) kind - 2 else if (kind >= ParamPick.BASE) kind else CellShapes.CIRCLE
    val offsetRows = grid == 1 && kind != 1 && kind != 2 && (kind < 11 || kind >= ParamPick.BASE)
    // its lines as a trail texture
    val line = if (kind == 1 || kind == 11 || kind == 12) ParamPick.of(m.p("lineLook")) else null
    val trail = line?.let { ShapeField.trail(it) }; val wide = m.p("lineWide")
    val gain = m.p("gain"); val flip = m.p("flip") > 0.5f
    if (this is GpuEffects) GpuPixelOps.halftone(cs, kind, keep, ink, paper, baseAng, cx, cy, grid, gain, flip, line, wide, w, h, gx, gy)?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        // coverage 0..1 of a screen at [ang] for darkness [dark] at the pixel
        fun cover(x: Float, y: Float, ang: Float, darkOf: (Float, Float) -> Float): Float {
            fun darkAt(px: Float, py: Float) = darkOf(px, py) * gain
            val r = Math.toRadians(ang.toDouble()); val co = cos(r).toFloat(); val si = sin(r).toFloat()
            val u = ((x - cx) * co + (y - cy) * si) / cs / gx; val v = (-(x - cx) * si + (y - cy) * co) / cs / gy
            // the middle of a cell back in the picture
            fun sx(a: Float, b: Float) = cx + (a * gx * co - b * gy * si) * cs
            fun sy(a: Float, b: Float) = cy + (a * gx * si + b * gy * co) * cs
            if (kind == 12) {
                val ru = sqrt(u * u + v * v)
                val cr = floor(ru) + 0.5f
                val k = if (ru > 0f) cr / ru else 0f
                val dark = darkAt(sx(u * k, v * k), sy(u * k, v * k))
                if (trail != null) return onTrail(trail, dark, ru - cr, atan2(v, u) / TAU * maxOf(1f, floor(cr * 1.5f)), wide)
                return ((dark * 0.5f - abs(ru - cr)) * cs + 0.5f).coerceIn(0f, 1f)
            }
            if (kind == 11) {
                val v2 = v - 0.3f * sin(u * 1.5707964f)
                val cu = floor(u) + 0.5f; val cv = floor(v2) + 0.5f
                val vv = cv + 0.3f * sin(cu * 1.5707964f)
                val dark = darkAt(sx(cu, vv), sy(cu, vv))
                if (trail != null) return onTrail(trail, dark, v2 - cv, u * 0.25f, wide)
                return ((dark * 0.5f - abs(v2 - cv)) * cs * gy + 0.5f).coerceIn(0f, 1f)
            }
            var cu = floor(u) + 0.5f; var cv = floor(v) + 0.5f
            if (offsetRows) {
                val row = floor(v / 0.866f)
                val off = if (row.toInt() and 1 != 0) 0.5f else 0f
                cu = floor(u - off) + 0.5f + off; cv = (row + 0.5f) * 0.866f
            }
            // the cell's center back in the picture
            val px = sx(cu, cv); val py = sy(cu, cv)
            val dark = darkAt(px, py)
            return if (kind == 1 && trail != null) onTrail(trail, dark, v - cv, u * 0.25f, wide)
            else if (kind == 1) {
                val half = dark * 0.5f
                ((half - abs(v - cv)) * cs * gy + 0.5f).coerceIn(0f, 1f)
            } else {
                val rad = sqrt(dark) * 0.71f
                if (shape != CellShapes.CIRCLE && rad < 0.02f) 0f
                else (-CellShapes.sdOf(shape, (u - cu) * gx, (v - cv) * gy, rad) * cs + 0.5f).coerceIn(0f, 1f)
            }
        }
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val s = src[i]; val al = Px.a(s)
            if (al == 0) continue
            val fx = x + 0.5f; val fy = y + 0.5f
            if (kind == 2) {
                // CMYK screens at their classic angles: subtractive on white paper
                fun chan(k: Int) = { px: Float, py: Float ->
                    val v = Px.at(src, w, h, px.toInt(), py.toInt(), true)
                    val rr = Px.r(v) / 255f; val gg = Px.g(v) / 255f; val bb = Px.b(v) / 255f
                    val kk = 1f - max(rr, max(gg, bb))
                    val d = if (kk >= 0.999f) 0f else when (k) { 0 -> (1f - rr - kk) / (1f - kk); 1 -> (1f - gg - kk) / (1f - kk); 2 -> (1f - bb - kk) / (1f - kk); else -> 0f }
                    if (k == 3) kk else d
                }
                val cC = cover(fx, fy, baseAng + 15f, chan(0)); val cM = cover(fx, fy, baseAng + 75f, chan(1))
                val cY = cover(fx, fy, baseAng, chan(2)); val cK = cover(fx, fy, baseAng + 45f, chan(3))
                val rr = 255f * (1f - cC) * (1f - cK); val gg = 255f * (1f - cM) * (1f - cK); val bb = 255f * (1f - cY) * (1f - cK)
                dst[i] = Px.argb(al, rr.roundToInt(), gg.roundToInt(), bb.roundToInt())
            } else {
                val k = cover(fx, fy, baseAng) { px, py -> Px.lum(Px.at(src, w, h, px.toInt(), py.toInt(), true)).let { l -> if (flip) l else 1f - l } }
                val inkHere = if (keep) Px.withAlpha(s, 255) else ink
                dst[i] = Px.withAlpha(Px.lerp(paper, inkHere, k), al)
            }
        }
    }
}

// ---- Dither & palettes -------------------------------------------------------------------------------

private fun bayer(n: Int): FloatArray {
    var m = floatArrayOf(0f, 2f, 3f, 1f)
    var size = 2
    while (size < n) {
        val s2 = size * 2
        val out = FloatArray(s2 * s2)
        for (y in 0 until size) for (x in 0 until size) {
            val v = m[y * size + x] * 4
            out[y * s2 + x] = v; out[y * s2 + x + size] = v + 2
            out[(y + size) * s2 + x] = v + 3; out[(y + size) * s2 + x + size] = v + 1
        }
        m = out; size = s2
    }
    return FloatArray(m.size) { (m[it] + 0.5f) / m.size }
}

/** The thresholds of the dither patterns that are not Bayer matrices (3 lines, 4 diagonal, 5 clusters, 6 grain). */
private fun ditherThreshold(pat: Int, x: Int, y: Int): Float = when (pat) {
    3 -> (y % 4 + 0.5f) / 4f
    4 -> ((x + y) % 4 + 0.5f) / 4f
    5 -> {
        val sx = x % 6 - 2.5f; val sy = y % 6 - 2.5f
        ((sx * sx + sy * sy + 0.1f * sx + 0.05f * sy) / 13f).coerceIn(0.02f, 0.98f)
    }
    // interleaved gradient noise: the same on every device
    else -> frac(52.982918f * frac(0.06711056f * x + 0.00583715f * y))
}

fun Effects.dither(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val pat = m.i("matrix")
    val n = when (pat) { 0 -> 2; 1 -> 4; else -> 8 }
    val tb = bayer(n)
    val levels = m.i("levels").coerceAtLeast(2)
    val two = m.p("twoColor") > 0.5f
    val dark = m.c("dark"); val light = m.c("light")
    val sc = m.p("scale").coerceAtLeast(1f)
    val strength = m.p("strength"); val off = m.p("bias") * (levels - 1)
    if (this is GpuEffects) GpuPixelOps.dither(n, pat, levels, two, dark, light, sc, strength, off, w, h)?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val s = src[i]; val al = Px.a(s)
            if (al == 0) continue
            val bx = (x / sc).toInt(); val by = (y / sc).toInt()
            val v = Px.at(src, w, h, (bx * sc + sc / 2).toInt(), (by * sc + sc / 2).toInt(), true)
            val thr = ((if (pat < 3) tb[(by % n) * n + (bx % n)] else ditherThreshold(pat, bx, by)) - 0.5f) * strength
            fun q(x0: Float): Float = (floor(x0 * (levels - 1) + 0.5f + thr + off) / (levels - 1)).coerceIn(0f, 1f)
            dst[i] = if (two) Px.withAlpha(Px.lerp(dark, light, q(Px.lum(v))), al)
            else Px.argb(al, (q(Px.r(v) / 255f) * 255).roundToInt(), (q(Px.g(v) / 255f) * 255).roundToInt(), (q(Px.b(v) / 255f) * 255).roundToInt())
        }
    }
}

private val PALETTES: List<IntArray> = listOf(
    intArrayOf(0xFF0F380F.toInt(), 0xFF306230.toInt(), 0xFF8BAC0F.toInt(), 0xFF9BBC0F.toInt()),
    intArrayOf(
        0xFF000000.toInt(), 0xFFFCFCFC.toInt(), 0xFFBCBCBC.toInt(), 0xFF7C7C7C.toInt(), 0xFFA80020.toInt(), 0xFFF83800.toInt(), 0xFFFCA044.toInt(),
        0xFFF8B800.toInt(), 0xFF00A800.toInt(), 0xFF58D854.toInt(), 0xFF0058F8.toInt(), 0xFF3CBCFC.toInt(), 0xFF6844FC.toInt(), 0xFFD800CC.toInt(),
        0xFFF878F8.toInt(), 0xFF503000.toInt(),
    ),
    intArrayOf(
        0xFF000000.toInt(), 0xFF0000AA.toInt(), 0xFF00AA00.toInt(), 0xFF00AAAA.toInt(), 0xFFAA0000.toInt(), 0xFFAA00AA.toInt(), 0xFFAA5500.toInt(), 0xFFAAAAAA.toInt(),
        0xFF555555.toInt(), 0xFF5555FF.toInt(), 0xFF55FF55.toInt(), 0xFF55FFFF.toInt(), 0xFFFF5555.toInt(), 0xFFFF55FF.toInt(), 0xFFFFFF55.toInt(), 0xFFFFFFFF.toInt(),
    ),
    intArrayOf(
        0xFF1A1C2C.toInt(), 0xFF5D275D.toInt(), 0xFFB13E53.toInt(), 0xFFEF7D57.toInt(), 0xFFFFCD75.toInt(), 0xFFA7F070.toInt(), 0xFF38B764.toInt(), 0xFF257179.toInt(),
        0xFF29366F.toInt(), 0xFF3B5DC9.toInt(), 0xFF41A6F6.toInt(), 0xFF73EFF7.toInt(), 0xFFF4F4F4.toInt(), 0xFF94B0C2.toInt(), 0xFF566C86.toInt(), 0xFF333C57.toInt(),
    ),
    intArrayOf(0xFF111111.toInt(), 0xFF555555.toInt(), 0xFFAAAAAA.toInt(), 0xFFF0F0F0.toInt()),
    intArrayOf(0xFF2B0F54.toInt(), 0xFFAB1F65.toInt(), 0xFFFF4F69.toInt(), 0xFFFF8142.toInt(), 0xFFFFDA45.toInt(), 0xFFFFF7F8.toInt()),
    intArrayOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt()),
    intArrayOf(0xFF0B0221.toInt(), 0xFF541388.toInt(), 0xFFD90368.toInt(), 0xFFFF9F1C.toInt(), 0xFF2EC4B6.toInt(), 0xFFF1FAEE.toInt()),
    intArrayOf(0xFF2B1A0F.toInt(), 0xFF5C3A21.toInt(), 0xFF96693F.toInt(), 0xFFCDA674.toInt(), 0xFFF5E6C8.toInt()),
    intArrayOf(0xFF1F1208.toInt(), 0xFF6B2D0F.toInt(), 0xFFB4531B.toInt(), 0xFFE39B2D.toInt(), 0xFF7A7A2B.toInt(), 0xFFF4E2B0.toInt()),
)

/** The colors of the ready-made palettes of the Retro palette effect, in the order of its choice ("Own colors" comes after them). */
object RetroPalettes { val colors: List<IntArray> get() = PALETTES }

fun Effects.retroPalette(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val which = m.i("palette")
    val pal = if (which >= PALETTES.size) IntArray(4) { m.c("own${it + 1}") or 0xFF000000.toInt() } else PALETTES[which.coerceIn(0, PALETTES.size - 1)]
    val strength = m.p("strength")
    val dith = m.p("dither") > 0.5f
    val tb = bayer(4)
    val sc = m.p("scale").coerceAtLeast(1f)
    val spread = 255f / pal.size
    if (this is GpuEffects) GpuPixelOps.retroPalette(pal, dith, sc, strength, w, h)?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val al = Px.a(src[i])
            if (al == 0) continue
            val bx = (x / sc).toInt(); val by = (y / sc).toInt()
            val v = Px.at(src, w, h, (bx * sc + sc / 2).toInt(), (by * sc + sc / 2).toInt(), true)
            val d = if (dith) (tb[(by % 4) * 4 + (bx % 4)] - 0.5f) * spread * strength else 0f
            val r = Px.r(v) + d; val g = Px.g(v) + d; val b = Px.b(v) + d
            var best = pal[0]; var bd = Float.MAX_VALUE
            for (p in pal) {
                val dr = r - Px.r(p); val dg = g - Px.g(p); val db = b - Px.b(p)
                val dd = 0.3f * dr * dr + 0.59f * dg * dg + 0.11f * db * db
                if (dd < bd) { bd = dd; best = p }
            }
            dst[i] = Px.withAlpha(best, al)
        }
    }
}

// ---- Emboss, sharpen, sketch, toon -----------------------------------------------------------------

fun Effects.emboss(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val ang = Math.toRadians((m.p("angle") + 360f * m.i("speed") * ctx.t).toDouble())
    val lx = cos(ang).toFloat(); val ly = sin(ang).toFloat()
    val depth = m.p("amount")
    val bevel = m.i("kind") == 1
    val bw = max(1f, m.p("size") * 0.06f * ctx.unit)
    val lit = m.c("light") or 0xFF000000.toInt(); val dim = m.c("shadow") or 0xFF000000.toInt()
    val plain = lit == 0xFFFFFFFF.toInt() && dim == 0xFF000000.toInt()
    val profile = m.i("profile")
    // (light and shadow in colors: drawn on the CPU)
    if (this is GpuEffects) (if (bevel || !plain) null else GpuPixelOps.emboss(lx, ly, depth, w, h))?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        val height = if (bevel) {
            val d = Px.distance(src, w, h, cap = bw)
            FloatArray(d.size) { (d[it] / bw).coerceIn(0f, 1f).let { k -> when (profile) { 1 -> k; 2 -> 1f - cos(k * PIF / 2); else -> sin(k * PIF / 2) } } }
        } else Px.lums(src, alphaWeighted = true)
        fun hgt(x: Int, y: Int) = height[y.coerceIn(0, h - 1) * w + x.coerceIn(0, w - 1)]
        val k = if (bevel) bw * 0.6f else 4f
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val s = src[i]; val al = Px.a(s)
            if (al == 0) continue
            val gx = (hgt(x + 1, y) - hgt(x - 1, y)) * k; val gy = (hgt(x, y + 1) - hgt(x, y - 1)) * k
            // lit where the surface faces the light (the light is at angle, pointing in)
            val shade = (-(gx * lx + gy * ly)).coerceIn(-1f, 1f) * depth
            if (!plain) {
                val base = if (bevel) s else Px.argb(al, 128, 128, 128)
                dst[i] = Px.withAlpha(Px.lerp(base, if (shade > 0f) lit else dim, abs(shade)), al)
                continue
            }
            dst[i] = if (bevel) {
                val f = if (shade > 0) shade * 255f else 0f
                val dk = if (shade < 0) 1f + shade else 1f
                Px.argb(al, (Px.r(s) * dk + f).roundToInt(), (Px.g(s) * dk + f).roundToInt(), (Px.b(s) * dk + f).roundToInt())
            } else {
                val v = (128 + shade * 127).roundToInt()
                Px.argb(al, v, v, v)
            }
        }
    }
}

fun Effects.sharpen(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val amt = m.p("amount") * 2.5f
    if (amt <= 0f) return Effects.Out.NONE
    val r = (1 + m.p("radius") * 4).roundToInt()
    val only = m.i("only"); val gray = m.p("gray") > 0.5f
    if (this is GpuEffects) GpuPixelOps.sharpen(amt, r, only, gray, w, h)?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        val ch = Array(3) { k -> FloatArray(src.size) { i -> when (k) { 0 -> Px.r(src[i]); 1 -> Px.g(src[i]); else -> Px.b(src[i]) }.toFloat() } }
        val bl = Array(3) { Px.blur(ch[it], w, h, r) }
        for (i in src.indices) {
            val al = Px.a(src[i]); if (al == 0) continue
            if (only != 0 || gray) {
                var dr = ch[0][i] - bl[0][i]; var dg = ch[1][i] - bl[1][i]; var db = ch[2][i] - bl[2][i]
                if (gray) { val d = 0.299f * dr + 0.587f * dg + 0.114f * db; dr = d; dg = d; db = d }
                if (only == 1) { dr = max(0f, dr); dg = max(0f, dg); db = max(0f, db) } else if (only == 2) { dr = min(0f, dr); dg = min(0f, dg); db = min(0f, db) }
                dst[i] = Px.argb(al, (ch[0][i] + dr * amt).roundToInt(), (ch[1][i] + dg * amt).roundToInt(), (ch[2][i] + db * amt).roundToInt())
                continue
            }
            dst[i] = Px.argb(
                al, (ch[0][i] + (ch[0][i] - bl[0][i]) * amt).roundToInt(), (ch[1][i] + (ch[1][i] - bl[1][i]) * amt).roundToInt(),
                (ch[2][i] + (ch[2][i] - bl[2][i]) * amt).roundToInt(),
            )
        }
    }
}

/** Edge strength 0..1 of the picture (its colors and its outline), lines [width] px wide. */
private fun edgeMap(src: IntArray, w: Int, h: Int, width: Int): FloatArray {
    val l = Px.lums(src, alphaWeighted = true)
    var e = Px.edges(l, w, h)
    if (width > 1) {
        val g = FloatArray(e.size)
        val r = width / 2
        for (y in 0 until h) for (x in 0 until w) {
            var mx = 0f
            for (dy in -r..r) for (dx in -r..r) mx = max(mx, e[(y + dy).coerceIn(0, h - 1) * w + (x + dx).coerceIn(0, w - 1)])
            g[y * w + x] = mx
        }
        e = g
    }
    return FloatArray(e.size) { (e[it] * 1.6f).coerceIn(0f, 1f) }
}

fun Effects.sketch(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val kind = m.i("kind")
    val amt = m.p("amount")
    val line = m.c("line"); val paper = m.c("paper")
    val width = 1 + (m.p("width") * 4).roundToInt()
    val sp = m.i("speed")
    val step = if (sp == 0) 0 else floor(ctx.t * sp).toInt()
    val least = m.p("least").coerceIn(0f, 0.95f); val shading = m.p("shade")
    if (this is GpuEffects) GpuPixelOps.sketch(kind, amt, line, paper, width, least, shading, if (sp == 0) 0 else ((hash01(step, 3, 1) - 0.5f) * 3).roundToInt(), if (sp == 0) 0 else ((hash01(step, 5, 2) - 0.5f) * 3).roundToInt(), w, h)?.let { drawShader(ctx.layer, it, c); return if (kind == 0) Effects.Out.DRAWN_NO_CLIP else Effects.Out.DRAWN }
    return pixelOp(ctx, c, if (kind == 0) Effects.Out.DRAWN_NO_CLIP else Effects.Out.DRAWN) { src0, dst ->
        // wiggle: a slightly moved copy each step (hand-drawn boil)
        val src = if (sp == 0) src0 else IntArray(src0.size) { i ->
            val x = i % w; val y = i / w
            Px.at(src0, w, h, x + ((hash01(step, 3, 1) - 0.5f) * 3).roundToInt(), y + ((hash01(step, 5, 2) - 0.5f) * 3).roundToInt())
        }
        val e = edgeMap(src, w, h, width)
        for (i in src.indices) {
            val s = src0[i]; val al = Px.a(s)
            val k = ((e[i] - least) / (1f - least) * amt * 1.5f).coerceIn(0f, 1f)
            dst[i] = when (kind) {
                0 -> Px.withAlpha(line, (k * 255).roundToInt())
                1 -> if (al == 0) 0 else {
                    // pencil: light gray shading by brightness, lines on paper
                    val shade = 1f - (1f - Px.lum(s)) * 0.35f * shading
                    Px.withAlpha(Px.lerp(Px.lerp(0xFF000000.toInt() or (paper and 0xFFFFFF), line, 1f - shade), line, k), al)
                }
                else -> if (al == 0) 0 else Px.withAlpha(Px.lerp(s, line, k), al)
            }
        }
    }
}

fun Effects.toon(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val n = m.i("levels").coerceAtLeast(2)
    val strength = m.p("edges")
    val line = m.c("line")
    val width = 1 + (m.p("width") * 3).roundToInt()
    val shadow = m.c("shadow"); val tint = Px.a(shadow) / 255f
    if (this is GpuEffects) GpuPixelOps.toon(n, strength, line, width, shadow, w, h)?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        val e = if (strength > 0f) edgeMap(src, w, h, width) else null
        for (i in src.indices) {
            val s = src[i]; val al = Px.a(s)
            if (al == 0) continue
            // bands of brightness, the hue kept
            val l = Px.lum(s).coerceAtLeast(0.02f)
            val q = ((floor(l * n) + 0.5f) / n).coerceIn(0f, 1f)
            val k = q / l
            var v = Px.argb(al, (Px.r(s) * k).roundToInt(), (Px.g(s) * k).roundToInt(), (Px.b(s) * k).roundToInt())
            // the darker bands toward the shadow color
            if (tint > 0f && q < 0.5f) v = Px.withAlpha(Px.lerp(v, Px.withAlpha(shadow, 255), (1f - 2f * q) * tint), al)
            if (e != null) v = Px.withAlpha(Px.lerp(v, line, (e[i] * strength * 1.5f).coerceIn(0f, 1f)), al)
            dst[i] = v
        }
    }
}

// ---- Oil paint / watercolor (Kuwahara) ------------------------------------------------------------------

fun Effects.oilPaint(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val r = (1 + m.p("radius") * 0.012f * ctx.unit).roundToInt().coerceIn(1, 12)
    val water = m.i("kind") == 1
    val amt = m.p("amount")
    val paper = m.c("paper"); val dark = m.p("pool")
    if (this is GpuEffects) GpuPixelOps.oilPaint(r, water, amt, paper, dark, w, h)?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        // summed-area tables of r, g, b and brightness²: every square's mean and spread in O(1)
        val W = w + 1
        val sr = DoubleArray(W * (h + 1)); val sg = DoubleArray(W * (h + 1)); val sb = DoubleArray(W * (h + 1)); val sl = DoubleArray(W * (h + 1)); val sl2 = DoubleArray(W * (h + 1))
        for (y in 0 until h) {
            var ar = 0.0; var ag = 0.0; var ab = 0.0; var al = 0.0; var al2 = 0.0
            for (x in 0 until w) {
                val v = src[y * w + x]
                ar += Px.r(v); ag += Px.g(v); ab += Px.b(v)
                val l = Px.lum(v).toDouble(); al += l; al2 += l * l
                val k = (y + 1) * W + x + 1
                sr[k] = sr[k - W] + ar; sg[k] = sg[k - W] + ag; sb[k] = sb[k - W] + ab; sl[k] = sl[k - W] + al; sl2[k] = sl2[k - W] + al2
            }
        }
        fun box(t: DoubleArray, x0: Int, y0: Int, x1: Int, y1: Int) = t[y1 * W + x1] - t[y0 * W + x1] - t[y1 * W + x0] + t[y0 * W + x0]
        val edge = if (water) Px.distance(src, w, h, cap = 6f) else null
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val s = src[i]; val al = Px.a(s)
            if (al == 0) continue
            var best = Double.MAX_VALUE; var br = 0.0; var bg = 0.0; var bb = 0.0
            for (q in 0 until 4) {
                val x0 = if (q % 2 == 0) (x - r).coerceAtLeast(0) else x
                val x1 = if (q % 2 == 0) x + 1 else (x + r + 1).coerceAtMost(w)
                val y0 = if (q < 2) (y - r).coerceAtLeast(0) else y
                val y1 = if (q < 2) y + 1 else (y + r + 1).coerceAtMost(h)
                val n = ((x1 - x0) * (y1 - y0)).toDouble()
                val mean = box(sl, x0, y0, x1, y1) / n
                val varc = box(sl2, x0, y0, x1, y1) / n - mean * mean
                if (varc < best) { best = varc; br = box(sr, x0, y0, x1, y1) / n; bg = box(sg, x0, y0, x1, y1) / n; bb = box(sb, x0, y0, x1, y1) / n }
            }
            var rr = br.toFloat(); var gg = bg.toFloat(); var bl = bb.toFloat()
            if (edge != null) {
                // watercolor: pigment pools at the edges, paper shows through, a little grain
                val pool = 1f - (edge[i] / 6f).coerceIn(0f, 1f)
                val grain = (Px.noise(x * 0.35f, y * 0.35f, 11) - 0.5f) * 30f
                val lift = 0.25f
                rr = (rr + (Px.r(paper) - rr) * lift) * (1f - 0.35f * pool * dark) + grain
                gg = (gg + (Px.g(paper) - gg) * lift) * (1f - 0.35f * pool * dark) + grain
                bl = (bl + (Px.b(paper) - bl) * lift) * (1f - 0.35f * pool * dark) + grain
            }
            val out = Px.argb(al, rr.roundToInt(), gg.roundToInt(), bl.roundToInt())
            dst[i] = if (amt >= 1f) out else Px.lerp(s, out, amt)
        }
    }
}

fun Effects.crosshatch(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val sp = 3f + m.p("spacing") * 0.03f * ctx.unit
    val dark = m.p("amount")
    val keep = m.p("keep") > 0.5f
    val line = m.c("line")
    val boil = m.i("speed")
    val step = if (boil == 0) 0 else floor(ctx.t * boil).toInt()
    val ox = hash01(step, 7, 3) * sp; val oy = hash01(step, 9, 4) * sp
    val ang = Math.toRadians(m.p("angle").toDouble())
    val ca = cos(ang).toFloat(); val sa = sin(ang).toFloat()
    val weight = m.p("weight")
    val layers = m.i("layers"); val from = m.p("from"); val paper = m.c("paper")
    if (this is GpuEffects) GpuPixelOps.crosshatch(sp, dark, keep, line, ox, oy, ca, sa, weight, layers, from, paper, w, h)?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val s = src[i]; val al = Px.a(s)
            if (al == 0) continue
            val l = Px.lum(s) - from
            val fx = x * ca + y * sa + ox; val fy = y * ca - x * sa + oy
            fun on(v: Float) = frac(v / sp) < weight
            var ink = 0f
            if (l < 0.85f && on(fx + fy)) ink = 1f
            if (layers >= 2 && l < 0.6f && on(fx - fy + 1000f)) ink = 1f
            if (layers >= 3 && l < 0.4f && on(fx * 1.414f)) ink = 1f
            if (layers >= 4 && l < 0.22f && on(fy * 1.414f)) ink = 1f
            val base = if (keep) s else paper or 0xFF000000.toInt()
            dst[i] = Px.withAlpha(Px.lerp(base, line, ink * dark), al)
        }
    }
}

fun Effects.stainedGlass(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val cs = 4f + m.p("size") * 0.08f * ctx.unit
    val lead = 0.5f + m.p("lead") * cs * 0.15f
    val kind = m.i("kind")
    val seed = m.i("seed")
    val leadCol = m.c("leadColor")
    val sp = m.i("speed")
    val vary = m.p("vary"); val bulge = m.p("bulge")
    // the panes are placed from the frame's corner
    val ox = ctx.frame.left.roundToInt(); val oy = ctx.frame.top.roundToInt()
    if (this is GpuEffects) GpuPixelOps.stainedGlass(cs, lead, kind, seed, leadCol, sp, ctx.t, w, h, ox, oy, vary, bulge)?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        for (py0 in 0 until h) for (px0 in 0 until w) {
            val x = px0 - ox; val y = py0 - oy
            val i = py0 * w + px0
            val al = Px.a(src[i])
            if (al == 0) continue
            var sx: Float; var sy: Float; var seam: Float
            when (kind) {
                1 -> {
                    val gx = floor(x / cs); val gy = floor(y / cs)
                    sx = (gx + 0.5f) * cs; sy = (gy + 0.5f) * cs
                    seam = min(min(x - gx * cs, (gx + 1) * cs - x), min(y - gy * cs, (gy + 1) * cs - y))
                }
                2 -> {
                    // hexagons: nearest of two offset grids
                    val hx = cs; val hy = cs * 0.866f
                    val r0 = floor(y / hy).toInt()
                    var bd = Float.MAX_VALUE; var bd2 = Float.MAX_VALUE; sx = 0f; sy = 0f
                    for (rr in r0 - 1..r0 + 1) {
                        val off = if (rr % 2 == 0) 0f else hx / 2
                        val c0 = floor((x - off) / hx).toInt()
                        for (cc in c0 - 1..c0 + 1) {
                            val px = cc * hx + off + hx / 2; val py = rr * hy + hy / 2
                            val d = (x - px) * (x - px) + (y - py) * (y - py)
                            if (d < bd) { bd2 = bd; bd = d; sx = px; sy = py } else if (d < bd2) bd2 = d
                        }
                    }
                    seam = (sqrt(bd2) - sqrt(bd)) / 2
                }
                3 -> {
                    // diamonds: square tiles turned by 45 degrees
                    val u = (x + y) * 0.7071068f; val v = (x - y) * 0.7071068f
                    val gu = floor(u / cs); val gv = floor(v / cs)
                    val cu = (gu + 0.5f) * cs; val cv = (gv + 0.5f) * cs
                    sx = (cu + cv) * 0.7071068f; sy = (cu - cv) * 0.7071068f
                    seam = min(min(u - gu * cs, (gu + 1) * cs - u), min(v - gv * cs, (gv + 1) * cs - v))
                }
                4 -> {
                    val bw = cs * 1.5f; val bh = cs * 0.75f
                    val row = floor(y / bh)
                    val off = if (row.toInt() and 1 != 0) bw / 2 else 0f
                    val gx = floor((x - off) / bw)
                    sx = (gx + 0.5f) * bw + off; sy = (row + 0.5f) * bh
                    val lx = x - off - gx * bw; val ly = y - row * bh
                    seam = min(min(lx, bw - lx), min(ly, bh - ly))
                }
                5 -> {
                    // triangles: a slanted grid, each rhombus cut in two
                    val th = cs * 0.866f
                    val b = y / th; val a = x / cs - b * 0.5f
                    val ga = floor(a); val gb = floor(b)
                    val fa = a - ga; val fb = b - gb
                    val upper = fa + fb > 1f
                    val mid = if (upper) 2f / 3f else 1f / 3f
                    sx = (ga + mid + (gb + mid) * 0.5f) * cs; sy = (gb + mid) * th
                    seam = th * if (upper) min(min(1f - fa, 1f - fb), fa + fb - 1f) else min(min(fa, fb), 1f - fa - fb)
                }
                else -> {
                    val gx = floor(x / cs).toInt(); val gy = floor(y / cs).toInt()
                    var bd = Float.MAX_VALUE; var bd2 = Float.MAX_VALUE; sx = 0f; sy = 0f
                    for (j in gy - 1..gy + 1) for (k in gx - 1..gx + 1) {
                        val px = (k + 0.15f + 0.7f * hash01(k, j, seed)) * cs
                        val py = (j + 0.15f + 0.7f * hash01(k, j, seed + 31)) * cs
                        val d = (x - px) * (x - px) + (y - py) * (y - py)
                        if (d < bd) { bd2 = bd; bd = d; sx = px; sy = py } else if (d < bd2) bd2 = d
                    }
                    seam = (sqrt(bd2) - sqrt(bd)) / 2
                }
            }
            var v = Px.at(src, w, h, (sx + ox).toInt(), (sy + oy).toInt(), true)
            if (Px.a(v) == 0) v = src[i]
            if (sp > 0) {
                // a shimmer of light moving over the panes
                val f = 0.85f + 0.3f * (0.5f + 0.5f * sin(TAU * (sp * ctx.t + hash01(sx.toInt(), sy.toInt(), 5))))
                v = Px.argb(255, (Px.r(v) * f).roundToInt(), (Px.g(v) * f).roundToInt(), (Px.b(v) * f).roundToInt())
            }
            if (vary > 0f || bulge > 0f) {
                // panes of their own brightness, lit from the top left like blown glass
                val f = (1f + vary * 1.2f * (hash01(floor(sx).toInt(), floor(sy).toInt(), 17) - 0.5f)) * (1f - bulge * 0.7f * ((x - sx) + (y - sy)) / cs)
                v = Px.argb(255, (Px.r(v) * f).roundToInt(), (Px.g(v) * f).roundToInt(), (Px.b(v) * f).roundToInt())
            }
            val k = ((lead - seam) + 0.5f).coerceIn(0f, 1f)
            dst[i] = Px.withAlpha(Px.lerp(v, leadCol, k), al)
        }
    }
}

// ---- ASCII art, image mosaic, vision --------------------------------------------------------------------

private val ASCII_SETS = listOf(" .:-=+*#%@", " ░▒▓█", "0011", " ilxkXWM", " ·∘○◉●", " ·+✶✦★", " ·♡♥", " ▫▪□■", " 1742305698")

fun Effects.asciiArt(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val cs = (4f + m.p("size") * 0.05f * ctx.unit).coerceAtLeast(4f)
    val set = ASCII_SETS[m.i("chars").coerceIn(0, ASCII_SETS.size - 1)]
    val own = m.p("color") > 0.5f
    val ink = m.c("ink"); val back = m.c("back")
    val sp = m.i("speed")
    val step = if (sp == 0) 0 else floor(ctx.t * sp).toInt()
    val px = readPixels(ctx.layer)
    paint.reset(); paint.isAntiAlias = true
    paint.typeface = Typeface.MONOSPACE
    val letter = m.p("letter"); val swap = m.p("swap") > 0.5f
    paint.isFakeBoldText = m.p("bold") > 0.5f
    paint.textSize = cs * 1.15f * letter
    paint.textAlign = Paint.Align.CENTER
    val cols = (w / cs).toInt() + 1; val rows = (h / cs).toInt() + 1
    var any = false
    for (j in 0 until rows) for (i in 0 until cols) {
        val cx = (i + 0.5f) * cs; val cy = (j + 0.5f) * cs
        val v = Px.at(px, w, h, cx.toInt(), cy.toInt())
        if (Px.a(v) < 40) continue
        any = true
        if (back ushr 24 != 0) { paint.color = back; c.drawRect(i * cs, j * cs, (i + 1) * cs, (j + 1) * cs, paint) }
        var k = (Px.lum(v) * (set.length - 1)).roundToInt()
        if (sp > 0 && set.length > 2) k = (k + ((hash01(i, j, step) - 0.5f) * 2f).roundToInt()).coerceIn(0, set.length - 1)
        if (swap) k = set.length - 1 - k
        // dark parts get the dense characters (light ink on the dark backdrop of a terminal)
        val ch = set[k.coerceIn(0, set.length - 1)]
        if (ch == ' ') continue
        paint.color = if (own) Px.withAlpha(v, 255) else ink
        c.drawText(ch.toString(), cx, cy + cs * 0.4f * letter, paint)
    }
    paint.typeface = null; paint.textAlign = Paint.Align.LEFT; paint.isFakeBoldText = false
    return if (any) Effects.Out.DRAWN else Effects.Out.NONE
}

fun Effects.selfMosaic(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val cs = (0.02f + m.p("size") * 0.08f) * ctx.unit
    val px = readPixels(ctx.layer)
    val b = ctx.bounds
    val bw = max(1f, b.width()); val bh = max(1f, b.height())
    val k = cs / max(bw, bh)
    val tint = m.p("amount")
    val spin = 360f * m.i("speed") * ctx.t
    val mat = Matrix()
    val layout = m.i("layout")
    val tilt = m.p("tilt") * 180f
    var any = false
    var row = 0
    var y = b.top + cs / 2
    while (y < b.bottom) {
        // offset rows: every other one half a tile to the right (one tile more at the left)
        var x = b.left + cs / 2 - (if (layout == 1 && row % 2 == 1) cs / 2 else 0f)
        var col = 0
        while (x < b.right) {
            val v = Px.at(px, w, h, x.toInt(), y.toInt())
            if (Px.a(v) > 60) {
                any = true
                val cm = ColorMatrix(floatArrayOf(
                    1f - tint + tint * Px.r(v) / 255f, 0f, 0f, 0f, 0f,
                    0f, 1f - tint + tint * Px.g(v) / 255f, 0f, 0f, 0f,
                    0f, 0f, 1f - tint + tint * Px.b(v) / 255f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ))
                paint.reset(); paint.isFilterBitmap = true; paint.isAntiAlias = true
                paint.colorFilter = ColorMatrixColorFilter(cm)
                mat.reset()
                mat.postTranslate(-ctx.center.x, -ctx.center.y)
                mat.postScale(k, k)
                // checkerboard: every other tile turns the other way
                val own = if (layout == 2 && (row + col) % 2 == 1) -spin else spin
                val turn = if (tilt > 0f) own + (hash01(col, row, 41) - 0.5f) * tilt else own
                if (turn != 0f) mat.postRotate(turn)
                mat.postTranslate(x, y)
                ctx.layer.draw(c, mat, paint)
            }
            x += cs
            col++
        }
        y += cs
        row++
    }
    paint.colorFilter = null
    return if (any) Effects.Out.DRAWN_NO_CLIP else Effects.Out.NONE
}

/** The thermal camera's color scales, cold to hot (seven colors each). */
internal val HEAT_PALETTES: List<IntArray> = listOf(
    longArrayOf(0xFF000010, 0xFF2A0A8C, 0xFF8F0FA6, 0xFFE0303A, 0xFFFF8A00, 0xFFFFE04D, 0xFFFFFFFF),
    longArrayOf(0xFF10007A, 0xFF0060FF, 0xFF00D0D0, 0xFF20C830, 0xFFF5E800, 0xFFFF6A00, 0xFFE00000),
    longArrayOf(0xFF000000, 0xFF2B2B2B, 0xFF555555, 0xFF808080, 0xFFAAAAAA, 0xFFD4D4D4, 0xFFFFFFFF),
    longArrayOf(0xFFFFFFFF, 0xFFD4D4D4, 0xFFAAAAAA, 0xFF808080, 0xFF555555, 0xFF2B2B2B, 0xFF000000),
    longArrayOf(0xFF001018, 0xFF003A6B, 0xFF00708F, 0xFF10A890, 0xFF6BD86B, 0xFFD8F060, 0xFFFFFFE0),
).map { a -> IntArray(a.size) { a[it].toInt() } }

fun Effects.vision(m: Effect, ctx: EffectContext, c: Canvas): Effects.Out {
    val kind = m.i("kind")
    val amt = m.p("amount")
    val nz = m.p("noise")
    val sp = m.i("speed")
    val step = if (sp == 0) 0 else floor(ctx.t * sp).toInt()
    val heat = HEAT_PALETTES[m.i("palette").coerceIn(0, HEAT_PALETTES.size - 1)]
    if (this is GpuEffects) GpuPixelOps.vision(kind, amt, nz, step, heat, w, h)?.let { drawOnIt(ctx.layer, it, c); return Effects.Out.DRAWN }
    return pixelOp(ctx, c) { src, dst ->
        val blurL = if (kind == 2) Px.blur(Px.lums(src, true), w, h, 3) else null
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val s = src[i]; val al = Px.a(s)
            if (al == 0) continue
            val l = Px.lum(s)
            val grain = (hash01(i, step, 91) - 0.5f) * nz
            val v = when (kind) {
                0 -> {
                    val f = ((l + grain * 0.3f).coerceIn(0f, 1f)) * (heat.size - 1)
                    val k = floor(f).toInt().coerceIn(0, heat.size - 2)
                    Px.lerp(heat[k], heat[k + 1], f - k)
                }
                1 -> {
                    val dx = (x - w / 2f) / w; val dy = (y - h / 2f) / h
                    val vig = (1f - (dx * dx + dy * dy) * 2.2f).coerceIn(0f, 1f)
                    val g = ((l * 1.6f + 0.08f + grain * 0.6f) * vig).coerceIn(0f, 1f)
                    Px.argb(255, (g * 90).roundToInt(), (g * 255).roundToInt(), (g * 70).roundToInt())
                }
                else -> {
                    val inv = 1f - l
                    val glow = blurL!![i] * 0.6f
                    val g = (inv * 0.8f + glow + grain * 0.3f).coerceIn(0f, 1f)
                    Px.argb(255, (g * 170).roundToInt(), (g * 220).roundToInt(), (g * 255).roundToInt())
                }
            }
            dst[i] = Px.withAlpha(Px.lerp(s, v, amt), al)
        }
    }
}
