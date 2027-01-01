package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Batch 10, set A: lens and camera looks. The passes' per-frame values come from a b10... function,
 * which the GPU port (GpuBatch10_A.kt) reads too. Lens looks are measured from the frame and go on
 * smoothly past it.
 */

/** The element's longer side in pixels. */
internal val Gx.b10Elem: Float get() = max(8f, max(bounds.width(), bounds.height()))

/** The frame's shorter side and half diagonal. */
internal val Gx.b10Min: Float get() = max(8f, min(frame.width(), frame.height()))
internal val Gx.b10Half: Float get() = max(8f, sqrt(frame.width() * frame.width() + frame.height() * frame.height()) * 0.5f)

/** Premultiplied color sum of samples. */
internal class B10Acc {
    var r = 0f; var g = 0f; var b = 0f; var a = 0f
    fun clear() { r = 0f; g = 0f; b = 0f; a = 0f }
    fun add(c: Int, w: Float) {
        val al = (c ushr 24) / 255f * w
        r += ((c shr 16) and 0xFF) / 255f * al; g += ((c shr 8) and 0xFF) / 255f * al; b += (c and 0xFF) / 255f * al; a += al
    }
}

/** The straight ARGB color of a premultiplied one. */
internal fun Gx.b10Out(r: Float, g: Float, b: Float, a: Float): Int =
    if (a <= 0.002f) 0 else rgb((cl(a) * 255f + 0.5f).toInt(), r / a, g / a, b / a)

/** A sample that repeats the layer's edge pixels outside it (lens effects). */
internal fun Gx.b10Smp(src: IntArray, x: Float, y: Float): Int = sample(src, x.coerceIn(0.5f, w - 0.5f), y.coerceIn(0.5f, h - 0.5f))

// ---- per-frame values ------------------------------------------------------------------------------

internal fun Gx.b10Mist(): FloatArray = floatArrayOf(
    max(2f, (0.025f + 0.11f * p("size")) * b10Min), amt * (0.9f + 0.1f * sin(TAU * sp * t)), p("lift") * amt, p("threshold") - 0.35f,
    if (p("stretch") == 0f) 1f else 2.5f.pow(-p("stretch")), if (p("stretch") == 0f) 1f else 2.5f.pow(p("stretch")), 0f, 0f,
)

internal fun Gx.b10Swirl(): FloatArray {
    val k = 1f + 0.25f * sin(TAU * sp * t)
    return floatArrayOf(frame.centerX(), frame.centerY(), b10Half, amt * 0.6f * k * (if (p("reverse") > 0.5f) -1f else 1f), 0.05f + 0.5f * p("clear"), amt, amt * p("fade"), amt * p("vig"))
}

internal fun Gx.b10Chroma(): FloatArray =
    floatArrayOf(
        frame.centerX(), frame.centerY(), b10Half, amt * (0.8f + 0.2f * sin(TAU * sp * t)) * (if (p("swap") > 0.5f) -1f else 1f),
        0.8f * p("clear"), 0.014f * (1f - p("clear")), i("mode").toFloat(), 0f,
    )

internal fun Gx.b10Hunt(): FloatArray {
    val q = TAU * sp * t
    val hunt = if (sp == 0) 0.8f else cl(abs(0.7f * sin(q + 0.6f) + 0.38f * sin(3f * q)))
    val v = hunt * (1f - p("rest")) + p("rest")
    val shape = i("shape")
    return floatArrayOf(
        frame.centerX(), frame.centerY(), v * amt * 0.048f * b10Min, 1f + 0.05f * amt * v * p("breathe"),
        if (shape == 3) 0.1f else if (shape == 2) 1.6f else 1f, if (shape == 2) 0.1f else if (shape == 3) 1.6f else 1f, if (shape == 1) 1f else 0f, 0f,
    )
}

internal fun Gx.b10Iris(): FloatArray {
    val open = if (sp == 0) 0.7f else 0.5f - 0.5f * cos(TAU * sp * t)
    val turn = open * 0.6f
    return floatArrayOf(
        frame.centerX(), frame.centerY(), b10Half, 1f + amt * (open - 0.55f) * 0.75f * p("swing"),
        max(0.5f, open * amt * 0.065f * b10Min), cos(turn), sin(turn), 0.42f + 0.42f * open,
        amt, p("dark"), i("shape").toFloat(), 0f,
    )
}

internal fun Gx.b10Drag(): FloatArray {
    val a = Math.toRadians(p("angle").toDouble()).toFloat()
    val len = (0.1f + 0.65f * p("length")) * b10Elem * amt * (0.8f + 0.2f * sin(TAU * sp * t))
    return floatArrayOf(cos(a), sin(a), len, p("threshold"), 0.06f * b10Elem * sin(TAU * sp * t) * p("curve"), amt, p("both"), p("fade"))
}

internal fun Gx.b10Rear(): FloatArray {
    val q = fr(n * t)
    val a = Math.toRadians(p("angle").toDouble()).toFloat()
    val d = (0.1f + 0.55f * p("distance")) * b10Elem
    val dx = -cos(a) * d; val dy = -sin(a) * d
    val move = sm(0f, 0.62f, q)
    val flash = sm(0.58f, 0.64f, q) * (1f - sm(0.64f, 0.8f, q))
    return floatArrayOf(
        dx, dy, dx * (1f - move), dy * (1f - move),
        flash * amt, sm(0f, 0.1f, q) * amt * p("streak"), sm(0.86f, 1f, q), p("tint"),
    )
}

/** Strobe copies: offsets of copy 0 (farthest) to K−1 (nearest) as x, y, opacity, flash. */
internal fun Gx.b10Strobe(): FloatArray {
    val k = i("copies").coerceIn(2, 8)
    val out = FloatArray(33)
    val q = fr(n * t + 0.3f)
    val shown = q * (k + 1.6f)
    val end = 1f - sm(0.9f, 1f, q)
    val a = Math.toRadians(p("angle").toDouble()).toFloat()
    val d = (0.2f + 0.9f * p("spread")) * b10Elem
    for (j in 0 until k) {
        val f = (k - j) / k.toFloat()
        out[j * 4] = -cos(a) * d * f
        out[j * 4 + 1] = -sin(a) * d * f - sin(PIF * f) * b10Elem * 0.22f * p("arc")
        out[j * 4 + 2] = sm(j.toFloat(), j + 0.2f, shown) * end * amt * (0.55f + 0.4f * j / k) * (if (own(k - j)) 1f else 0f)
        out[j * 4 + 3] = 1f - sm(0f, 0.9f, shown - j)
    }
    out[32] = k.toFloat()
    return out
}

/** Strobe copies' own turn and size, inverted (cos, sin per copy); all 1, 0 = as they are. */
internal fun Gx.b10StrobeTurn(k: Int): FloatArray {
    val out = FloatArray(16)
    for (j in 0 until 8) {
        val f = max(0, k - j) / k.toFloat()
        val a = Math.toRadians((-p("turn") * max(0, k - j)).toDouble()).toFloat()
        val s = 1f + (p("grow") - 1f) * f
        out[j * 2] = cos(a) / s; out[j * 2 + 1] = sin(a) / s
    }
    return out
}

internal fun GenReg.batch10AFx() {
    val C = EffectGroup.CAMERA

    fx(
        EffectType.PROMIST_BLOOM, "Pro-mist bloom", C,
        "Gentle milky glow with a low-contrast feel.",
        listOf(amount(def = 0.8f), size("Glow size", 0.5f), f("lift", "Milky blacks", 0f, 1f, 0.55f), speed("Breaths / loop", 0, 4, 1),
            f("threshold", "Glows from brighter than", 0f, 0.9f, 0.35f), f("stretch", "Glow wide ↔ tall", -1f, 1f, 0f, TrackHint.WIDTH),
        ),
        pass {
            if (amt <= 0f) return@pass null
            val v = b10Mist(); val tint = col("color")
            val ox = FloatArray(28); val oy = FloatArray(28)
            for (i in 0 until 28) {
                val rr = sqrt((i + 0.5f) / 28f) * v[0]; val an = i * 2.399963f
                ox[i] = cos(an) * rr * v[4]; oy[i] = sin(an) * rr * v[5]
            }
            PassFn { src, dst ->
                val acc = B10Acc()
                for (y in 0 until h) for (x in 0 until w) {
                    val s = src[y * w + x]
                    acc.clear()
                    for (i in 0 until 28) {
                        val c = sample(src, x + 0.5f + ox[i], y + 0.5f + oy[i])
                        if (c ushr 24 == 0) continue
                        val br = 0.12f + 0.88f * sm(0.35f + v[3], 0.95f + v[3], lum(c))
                        acc.add(c, br)
                    }
                    val gain = v[1] * 0.9f / 28f
                    val gr = acc.r * gain * rf(tint); val gg = acc.g * gain * gf(tint); val gb = acc.b * gain * bf(tint)
                    val ga = max(gr, max(gg, gb))
                    val al = A(s) / 255f
                    if (al <= 0f && ga <= 0.002f) continue
                    val lf = v[2] * 0.32f
                    val pr = (rf(s) * (1f - lf) + lf * rf(tint) * 0.85f) * al
                    val pg = (gf(s) * (1f - lf) + lf * gf(tint) * 0.85f) * al
                    val pb = (bf(s) * (1f - lf) + lf * bf(tint) * 0.85f) * al
                    dst[y * w + x] = b10Out(pr + gr * (1f - pr), pg + gg * (1f - pg), pb + gb * (1f - pb), al + ga * (1f - al))
                }
            }
        },
        colors = listOf(col("color", "Mist", 0xFFFFF1E4)), clip = false,
    )

    fx(
        EffectType.VINTAGE_SWIRL, "Vintage lens swirl", C,
        "Edge sharpness drops with subtle swirl.",
        listOf(amount(def = 0.8f), f("clear", "Sharp center", 0f, 1f, 0.3f, TrackHint.WIDTH), speed("Breaths / loop", 0, 4, 1),
            b("reverse", "Swirl the other way", false), f("fade", "Faded colors", 0f, 1f, 1f), f("vig", "Dark corners", 0f, 2f, 1f),
        ),
        pass {
            if (amt <= 0f) return@pass null
            val v = b10Swirl()
            PassFn { src, dst ->
                val acc = B10Acc()
                for (y in 0 until h) for (x in 0 until w) {
                    val dx = x + 0.5f - v[0]; val dy = y + 0.5f - v[1]
                    val r = sqrt(dx * dx + dy * dy) / v[2]
                    val wt = sm(v[4], v[4] + 0.6f, r)
                    acc.clear()
                    val soft = v[2] * 0.075f * wt * v[5]
                    for (i in 0 until 16) {
                        val a = v[3] * wt * ((i / 15f - 0.5f) * 0.8f + 0.25f * wt)
                        val rr = sqrt((i + 0.5f) / 16f) * soft; val an = i * 2.399963f
                        val ca = cos(a); val sa = sin(a)
                        acc.add(b10Smp(src, v[0] + dx * ca - dy * sa + cos(an) * rr, v[1] + dx * sa + dy * ca + sin(an) * rr), 1f / 16f)
                    }
                    if (acc.a <= 0.002f) continue
                    val vig = 1f - 0.4f * v[7] * sm(0.45f, 1.15f, r)
                    val cr = acc.r / acc.a; val cg = acc.g / acc.a; val cb = acc.b / acc.a
                    val s = v[6]
                    dst[y * w + x] = rgb(
                        (cl(acc.a) * 255f + 0.5f).toInt(),
                        lerp(cr, cr * 1.04f + 0.05f, s) * vig, lerp(cg, cg * 0.98f + 0.03f, s) * vig, lerp(cb, cb * 0.84f + 0.03f, s) * vig,
                    )
                }
            }
        },
        clip = false,
    )

    fx(
        EffectType.CHROMA_EDGE_PULL, "Chromatic edge pull", C,
        "Edge color fringes growing toward corners.",
        listOf(amount(def = 0.8f), speed("Pulls / loop", 0, 4, 1),
            ch("mode", "Pulls", 0, "Toward the corners", "Sideways", "Up and down", "Around"), f("clear", "Sharp center", 0f, 1f, 0f, TrackHint.WIDTH), b("swap", "Swap red and blue", false),
        ),
        pass {
            if (amt <= 0f) return@pass null
            val v = b10Chroma(); val mode = v[6].toInt()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val px = x + 0.5f; val py = y + 0.5f
                    val dx = px - v[0]; val dy = py - v[1]
                    val len = max(1e-3f, sqrt(dx * dx + dy * dy))
                    val r = max(0f, min(1.6f, len / v[2]) - v[4])
                    val off = v[2] * v[3] * (v[5] + 0.085f * r * r)
                    val ox = (when (mode) { 1 -> 1f; 2 -> 0f; 3 -> -dy / len; else -> dx / len }) * off
                    val oy = (when (mode) { 1 -> 0f; 2 -> 1f; 3 -> dx / len; else -> dy / len }) * off
                    val g = src[y * w + x]
                    val r1 = b10Smp(src, px - ox, py - oy); val r2 = b10Smp(src, px - ox * 0.6f, py - oy * 0.6f)
                    val b1 = b10Smp(src, px + ox, py + oy); val b2 = b10Smp(src, px + ox * 0.6f, py + oy * 0.6f)
                    val ra1 = A(r1) / 255f; val ra2 = A(r2) / 255f; val ba1 = A(b1) / 255f; val ba2 = A(b2) / 255f
                    val ga = A(g) / 255f
                    val al = max(ga, max((ra1 + ra2) * 0.5f, (ba1 + ba2) * 0.5f))
                    if (al <= 0.002f) continue
                    dst[y * w + x] = b10Out((rf(r1) * ra1 + rf(r2) * ra2) * 0.5f, gf(g) * ga, (bf(b1) * ba1 + bf(b2) * ba2) * 0.5f, al)
                }
            }
        },
        clip = false,
    )

    fx(
        EffectType.FOCUS_HUNTING, "Focus hunting", C,
        "Sharpness wavers in and out, searching for focus.",
        listOf(amount(def = 0.7f), speed("Searches / loop", 0, 4, 1),
            f("rest", "Never quite sharp", 0f, 0.9f, 0f), f("breathe", "Focus breathing", 0f, 4f, 1f), ch("shape", "Blur shape", 0, "Round", "Rings", "Sideways", "Up and down"),
        ),
        pass {
            if (amt <= 0f) return@pass null
            val v = b10Hunt()
            PassFn { src, dst ->
                val acc = B10Acc()
                for (y in 0 until h) for (x in 0 until w) {
                    val bx = v[0] + (x + 0.5f - v[0]) / v[3]; val by = v[1] + (y + 0.5f - v[1]) / v[3]
                    acc.clear()
                    var ws = 0f
                    for (i in 0 until 24) {
                        val fr0 = sqrt((i + 0.5f) / 24f)
                        val rr = (fr0 + (1f - fr0) * v[6]) * v[2]; val an = i * 2.399963f
                        val c = b10Smp(src, bx + cos(an) * rr * v[4], by + sin(an) * rr * v[5])
                        val wt = 1f + 2.5f * sm(0.7f, 1f, lum(c))
                        acc.add(c, wt); ws += wt
                    }
                    dst[y * w + x] = b10Out(acc.r / ws, acc.g / ws, acc.b / ws, acc.a / ws)
                }
            }
        },
        clip = false,
    )

    fx(
        EffectType.IRIS_PULSE, "Iris pulse", C,
        "Exposure and depth of field pulse with the aperture.",
        listOf(amount(def = 0.8f), speed("Pulses / loop", 0, 4, 1),
            ch("shape", "Opening", 0, "Hexagon", "Round", "Square"), f("dark", "Dark blades", 0f, 1f, 0.75f, TrackHint.OPACITY), f("swing", "Exposure swing", 0f, 1.8f, 1f),
        ),
        pass {
            if (amt <= 0f) return@pass null
            val v = b10Iris(); val shape = v[10].toInt()
            // two rings of a hexagon of taps, turned with the aperture blades
            val ox = FloatArray(19); val oy = FloatArray(19)
            var k = 1
            for (ring in 1..2) for (side in 0 until 6) for (j in 0 until ring) {
                val a0 = TAU * side / 6f; val a1 = TAU * (side + 1) / 6f
                val f = j / ring.toFloat()
                val hx = (cos(a0) * (1f - f) + cos(a1) * f) * ring / 2f
                val hy = (sin(a0) * (1f - f) + sin(a1) * f) * ring / 2f
                ox[k] = hx * v[5] - hy * v[6]; oy[k] = hx * v[6] + hy * v[5]; k++
            }
            PassFn { src, dst ->
                val acc = B10Acc()
                for (y in 0 until h) for (x in 0 until w) {
                    val dx = x + 0.5f - v[0]; val dy = y + 0.5f - v[1]
                    val r = sqrt(dx * dx + dy * dy) / v[2]
                    val rb = v[4] * (0.2f + 0.8f * sm(0.1f, 0.6f, r))
                    acc.clear()
                    for (i in 0 until 19) acc.add(b10Smp(src, x + 0.5f + ox[i] * rb, y + 0.5f + oy[i] * rb), 1f / 19f)
                    if (acc.a <= 0.002f) continue
                    val qx = (dx * v[5] + dy * v[6]) / v[2]; val qy = (-dx * v[6] + dy * v[5]) / v[2]
                    val hex = when (shape) {
                        1 -> r
                        2 -> max(abs(qx), abs(qy))
                        else -> max(abs(qx), max(abs(qx * 0.5f + qy * 0.8660254f), abs(qx * 0.5f - qy * 0.8660254f)))
                    }
                    val lit = v[3] * (1f - v[9] * v[8] * sm(v[7], v[7] + 0.12f, hex))
                    dst[y * w + x] = b10Out(min(acc.a, acc.r * lit), min(acc.a, acc.g * lit), min(acc.a, acc.b * lit), acc.a)
                }
            }
        },
        clip = false,
    )

    fx(
        EffectType.LENS_CLEAN_WIPE, "Lens cleaning wipe", C,
        "A cloth wipes a smudge from the lens in an arc.",
        listOf(amount(def = 0.8f), size("Smudge size", 0.5f), speed("Wipes / loop", 1, 4, 1), seed(),
            f("pos", "Smudge height", 0.15f, 0.85f, 0.45f, TrackHint.HEIGHT).down(), n("prints", "Fingerprints", 0, 2, 2, TrackHint.PLAIN), b("reverse", "Wipe the other way", false),
        ),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val q = fr(n * t)
            val f = frame; val m = b10Min
            val s = m * (0.16f + 0.24f * p("size"))
            val px = f.centerX(); val py = f.bottom + f.height() * 0.2f
            val rr = py - (f.top + f.height() * p("pos"))
            val sx = px; val sy = py - rr
            val way = if (p("reverse") > 0.5f) -1f else 1f
            val a0 = -90f - 48f * way; val a1 = -90f + 48f * way
            val dirt = col("dirt"); val print = if (dirt == 0xFFE8E4D0.toInt()) 0x80F4F0E0.toInt() else withA(dirt, 0x80)
            val prog = sm(0.22f, 0.78f, q)
            val th = a0 + (a1 - a0) * prog
            val vis = sm(0f, 0.08f, q) * (1f - sm(0.8f, 0.93f, q))
            val oval = RectF(px - rr, py - rr, px + rr, py + rr)
            if (vis > 0.01f) {
                c.saveLayerAlpha(null, (255 * vis * cl(amt * 1.2f)).toInt())
                for (k in 0 until 5) {
                    val bx = sx + (hash(k, 1) - 0.5f) * s * 1.2f; val by = sy + (hash(k, 2) - 0.5f) * s * 0.9f
                    val br = s * (0.45f + 0.4f * hash(k, 3))
                    p.reset(); p.isAntiAlias = true
                    p.shader = RadialGradient(bx, by, br, withA(dirt, 0x70), withA(dirt, 0), Shader.TileMode.CLAMP)
                    c.drawCircle(bx, by, br, p); p.shader = null
                }
                // two fingerprints: broken ridges around a core
                for (k in 0 until i("prints")) {
                    val bx = sx + (if (k == 0) -0.25f else 0.4f) * s; val by = sy + (if (k == 0) 0.05f else -0.15f) * s
                    c.save(); c.rotate(-35f + 70f * k + 20f * hash(k, 4), bx, by)
                    for (j in 1..6) {
                        val rx = s * 0.07f * j * (1f - 0.25f * k); val ry = rx * 1.35f
                        stroke(p, print, max(1f, s * 0.028f))
                        val st = 360f * hash(k * 10 + j, 5)
                        c.drawArc(bx - rx, by - ry, bx + rx, by + ry, st, 150f, false, p)
                        c.drawArc(bx - rx, by - ry, bx + rx, by + ry, st + 180f, 140f, false, p)
                    }
                    c.restore()
                }
                if (prog > 0f) {
                    p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = s * 2.2f
                    p.strokeCap = Paint.Cap.ROUND
                    p.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
                    c.drawArc(oval, a0 - 20f * way, th - a0 + 20f * way, false, p)
                    p.xfermode = null
                }
                c.restore()
            }
            // the cloth: a folded square pressed on the glass, swung along the arc
            val show = sm(0.14f, 0.24f, q) * (1f - sm(0.76f, 0.86f, q))
            if (show > 0.01f) {
                val an = Math.toRadians(th.toDouble()).toFloat()
                val cxx = px + rr * cos(an); val cyy = py + rr * sin(an)
                val d = s * 0.85f
                val cc = col("color")
                c.save(); c.translate(cxx, cyy); c.rotate(th + 90f + 8f * sin(TAU * 3f * prog))
                val path = Path()
                path.moveTo(-d, -d * 0.8f); path.quadTo(0f, -d * 1.05f, d * 0.95f, -d * 0.85f)
                path.quadTo(d * 1.15f, 0f, d, d * 0.9f); path.quadTo(0f, d * 0.7f, -d * 0.9f, d)
                path.quadTo(-d * 0.75f, 0f, -d, -d * 0.8f); path.close()
                fill(p, fade(0x50000000, show)); c.save(); c.translate(d * 0.1f, d * 0.16f); c.drawPath(path, p); c.restore()
                fill(p, fade(cc, show)); c.drawPath(path, p)
                val fold = Path()
                fold.moveTo(-d * 0.45f, -d * 0.9f); fold.quadTo(d * 0.1f, 0f, d, d * 0.9f)
                fold.lineTo(d * 0.95f, -d * 0.85f); fold.close()
                fill(p, fade(0x45FFFFFF, show)); c.drawPath(fold, p)
                stroke(p, fade(0xB0183048.toInt(), show), max(1f, d * 0.045f)); c.drawPath(path, p)
                c.drawLine(-d * 0.45f, -d * 0.9f, d * 0.4f, d * 0.25f, p)
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Cloth", 0xFF5AA9E6), col("dirt", "Smudge", 0xFFE8E4D0)), blend = ModBlend.OVER, clip = false,
    )

    fx(
        EffectType.FOCUS_RING, "Soft edge focus ring", C,
        "A visible rotating focus ring with ticks near the edge.",
        listOf(amount(def = 0.85f), size("Ring size", 0.6f), speed("Turns back and forth", 0, 4, 1),
            ch("motion", "Turning", 0, "Back and forth", "Round and round"), f("band", "Ring width", 0.5f, 2f, 1f, TrackHint.WIDTH), f("dark", "Dark outside", 0f, 1f, 1f, TrackHint.OPACITY),
        ),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val f = frame; val m = b10Min
            val x = f.centerX(); val y = f.centerY()
            val rr = m * (0.34f + 0.2f * p("size"))
            val bw = max(4f, m * 0.085f) * p("band")
            val al = cl(amt * 1.15f)
            p.reset(); p.isAntiAlias = true
            val outer = rr + bw * 2.5f
            p.shader = RadialGradient(x, y, outer, intArrayOf(0, 0, fade(0xC8000000.toInt(), al * p("dark"))), floatArrayOf(0f, (rr - bw) / outer, 1f), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p); p.shader = null
            stroke(p, fade(0x90101014.toInt(), al), bw); c.drawCircle(x, y, rr, p)
            stroke(p, fade(0xCCFFFFFF.toInt(), al), max(1f, m * 0.005f))
            c.drawCircle(x, y, rr - bw / 2f, p); c.drawCircle(x, y, rr + bw / 2f, p)
            val turn = if (i("motion") == 1) 360f * fr(sp * t) else 75f * sin(TAU * sp * t)
            val labels = arrayOf("0.5", "0.8", "1.2", "2", "3", "5", "10", "∞")
            c.save(); c.rotate(turn, x, y)
            for (k in 0 until 72) {
                val long = k % 9 == 0
                stroke(p, fade(0xE6FFFFFF.toInt(), al), max(1f, m * (if (long) 0.008f else 0.004f)))
                c.drawLine(x, y - rr - bw * 0.46f, x, y - rr - bw * (if (long) 0.05f else 0.22f), p)
                if (long) text(c, p, labels[k / 9], x, y - rr + bw * 0.2f, max(5f, bw * 0.42f), fade(col("color"), al))
                c.rotate(5f, x, y)
            }
            c.restore()
            val path = Path()
            path.moveTo(x, y - rr - bw * 0.5f); path.lineTo(x - bw * 0.28f, y - rr - bw * 0.95f)
            path.lineTo(x + bw * 0.28f, y - rr - bw * 0.95f); path.close()
            fill(p, fade(col("mark"), al)); c.drawPath(path, p)
            true
        },
        colors = listOf(col("color", "Numbers", 0xFFFFE9A8), col("mark", "Pointer", 0xFFFF7A1A)), blend = ModBlend.OVER, clip = false,
    )

    fx(
        EffectType.SLOW_SHUTTER_DRAG, "Slow shutter drag", C,
        "Motion trails stretch behind bright movement.",
        listOf(amount(def = 0.9f), f("length", "Trail length", 0f, 1f, 0.55f, TrackHint.WIDTH), ang(def = 180f), f("threshold", "Only brighter than", 0f, 0.9f, 0.45f), speed("Drags / loop", 0, 4, 1),
            f("curve", "Curve", 0f, 4f, 1f), f("fade", "Fades out", 0f, 1f, 0.85f), b("both", "Trails both ways", false),
        ),
        pass {
            if (amt <= 0f) return@pass null
            val v = b10Drag()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    var tr = 0f; var tg = 0f; var tb = 0f; var ta = 0f
                    for (i in 1..28) {
                        val f = i / 28f
                        val d = if (v[6] > 0.5f && i % 2 == 1) -f else f
                        val bend = sin(PIF * f) * v[4]
                        val c = sample(src, x + 0.5f - v[0] * v[2] * d + v[1] * bend, y + 0.5f - v[1] * v[2] * d - v[0] * bend)
                        if (c ushr 24 == 0) continue
                        val k = A(c) / 255f * sm(v[3], v[3] + 0.25f, lum(c)) * (1f - v[7] * f)
                        tr = max(tr, rf(c) * k); tg = max(tg, gf(c) * k); tb = max(tb, bf(c) * k); ta = max(ta, k)
                    }
                    val s = src[y * w + x]; val al = A(s) / 255f
                    if (al <= 0f && ta <= 0.002f) continue
                    val pr = rf(s) * al; val pg = gf(s) * al; val pb = bf(s) * al
                    val k = 0.55f + 0.45f * (1f - al)
                    dst[y * w + x] = b10Out(pr + tr * k * (1f - pr), pg + tg * k * (1f - pg), pb + tb * k * (1f - pb), al + ta * (1f - al))
                }
            }
        },
        clip = false,
    )

    fx(
        EffectType.REAR_CURTAIN, "Rear curtain flash", C,
        "Streaks first and a sharp image at the end.",
        listOf(amount(def = 0.9f), f("distance", "Travel", 0f, 1f, 0.55f, TrackHint.WIDTH), ang(def = -15f), speed("Shots / loop", 1, 4, 1),
            f("streak", "Streaks", 0f, 1.2f, 1f, TrackHint.OPACITY), f("tint", "Streak tint", 0f, 1f, 0.6f),
        ),
        pass {
            if (amt <= 0f) return@pass null
            val v = b10Rear(); val tint = col("color"); val fc = col("flash")
            PassFn { src, dst ->
                val acc = B10Acc()
                for (y in 0 until h) for (x in 0 until w) {
                    val px = x + 0.5f; val py = y + 0.5f
                    acc.clear()
                    for (i in 0 until 24) {
                        val f = i / 23f
                        acc.add(sample(src, px - lerp(v[0], v[2], f), py - lerp(v[1], v[3], f)), (0.4f + 0.6f * f) / 24f)
                    }
                    val ta = min(0.8f, acc.a * 1.9f) * v[5]
                    val k = if (acc.a > 1e-4f) ta / acc.a else 0f
                    val tr = acc.r * k * lerp(1f, rf(tint), v[7]); val tg = acc.g * k * lerp(1f, gf(tint), v[7]); val tb = acc.b * k * lerp(1f, bf(tint), v[7])
                    val s = sample(src, px - v[2], py - v[3]); val al = A(s) / 255f
                    var r = lerp(rf(s), rf(fc), v[4] * 0.8f) * al + tr * (1f - al)
                    var g = lerp(gf(s), gf(fc), v[4] * 0.8f) * al + tg * (1f - al)
                    var b = lerp(bf(s), bf(fc), v[4] * 0.8f) * al + tb * (1f - al)
                    var a = al + ta * (1f - al)
                    if (v[6] > 0f) {
                        val o = sample(src, px - v[0], py - v[1]); val oa = A(o) / 255f
                        r = lerp(r, rf(o) * oa, v[6]); g = lerp(g, gf(o) * oa, v[6]); b = lerp(b, bf(o) * oa, v[6]); a = lerp(a, oa, v[6])
                    }
                    dst[y * w + x] = b10Out(r, g, b, a)
                }
            }
        },
        colors = listOf(col("color", "Streak tint", 0xFFFFB347), col("flash", "Flash", 0xFFFFFFFF)), clip = false,
    )

    fx(
        EffectType.STROBE_PHOTO, "Strobe photo", C,
        "Several sharp ghost copies at fixed intervals.",
        listOf(amount(def = 0.9f), n("copies", "Flashes", 2, 8, 5, TrackHint.PLAIN), f("spread", "Spread", 0f, 1f, 0.45f, TrackHint.WIDTH), ang(def = 0f), f("arc", "Arc", 0f, 1f, 0.7f), speed("Sequences / loop", 1, 4, 1),
            f("turn", "Turn per flash", -90f, 90f, 0f, TrackHint.ANGLE, "%.0f°"), f("grow", "Size of the first copy", 0.3f, 2f, 1f, TrackHint.WIDTH), f("tint", "Tint strength", 0f, 1f, 0.3f),
        ),
        pass {
            if (amt <= 0f) return@pass null
            val v = b10Strobe(); val k = v[32].toInt(); val tint = col("color"); val fc = col("flash"); val ts = p("tint")
            val moved = p("turn") != 0f || p("grow") != 1f; val mv = b10StrobeTurn(k)
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val px = x + 0.5f; val py = y + 0.5f
                    var r = 0f; var g = 0f; var b = 0f; var a = 0f
                    for (j in 0 until k) {
                        val op = v[j * 4 + 2]
                        if (op <= 0f) continue
                        val qx = px - v[j * 4]; val qy = py - v[j * 4 + 1]
                        val cs = mv[j * 2]; val sn = mv[j * 2 + 1]
                        val c = if (moved) sample(src, cx + (qx - cx) * cs - (qy - cy) * sn, cy + (qx - cx) * sn + (qy - cy) * cs) else sample(src, qx, qy)
                        val al = A(c) / 255f * op
                        if (al <= 0f) continue
                        val fl = v[j * 4 + 3]
                        r = lerp(lerp(rf(c), rf(tint), ts), rf(fc), fl) * al + r * (1f - al)
                        g = lerp(lerp(gf(c), gf(tint), ts), gf(fc), fl) * al + g * (1f - al)
                        b = lerp(lerp(bf(c), bf(tint), ts), bf(fc), fl) * al + b * (1f - al)
                        a = al + a * (1f - al)
                    }
                    val s = src[y * w + x]; val al = if (itself) A(s) / 255f else 0f
                    dst[y * w + x] = b10Out(rf(s) * al + r * (1f - al), gf(s) * al + g * (1f - al), bf(s) * al + b * (1f - al), al + a * (1f - al))
                }
            }
        },
        colors = listOf(col("color", "Ghost tint", 0xFF6FA8FF), col("flash", "Flash", 0xFFFFFFFF)), clip = false,
    )

    fx(
        EffectType.LONG_EXPOSURE_STARS, "Long exposure stars", C,
        "Star trails in circles on the sky.",
        listOf(amount(def = 0.85f), n("count", "Stars", 20, 250, 110, TrackHint.PLAIN), f("trail", "Trail length", 0f, 1f, 0.6f, TrackHint.WIDTH), f("night", "Night tint", 0f, 1f, 0.5f), speed("Exposures / loop", 1, 4, 1), seed(),
            f("poleX", "Pole left ↔ right", 0f, 1f, 0.56f), f("poleY", "Pole height", 0f, 1f, 0.3f, TrackHint.HEIGHT).down(), b("reverse", "Turn the other way", false),
        ),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val f = frame; val m = b10Min
            c.drawColor(fade(col("sky"), p("night") * amt * 0.7f))
            val x = f.left + f.width() * p("poleX"); val y = f.top + f.height() * p("poleY")
            val base = sqrt(f.width() * f.width() + f.height() * f.height()) * 0.82f
            var far = 0f
            for (k in 0 until 4) {
                val dx = (if (k % 2 == 0) 0f else w.toFloat()) - x; val dy = (if (k < 2) 0f else h.toFloat()) - y
                far = max(far, sqrt(dx * dx + dy * dy))
            }
            val cnt = i("count")
            val total = min(900, (cnt * max(1f, (far * far) / (base * base))).toInt())
            val way = if (p("reverse") > 0.5f) -1f else 1f
            val expo = 0.25f + 0.75f * (0.5f - 0.5f * cos(TAU * n * t))
            val sweep = (15f + 85f * p("trail")) * expo * way
            val tint = col("color"); val warm = col("color2")
            val oval = RectF()
            val lw = max(1f, m * 0.0045f)
            for (k in 0 until total) {
                // the first [cnt] fill the frame; the rest lie farther out, seen when zoomed out
                val r = if (k < cnt) sqrt(hash(k, 1)) * base else sqrt(base * base + hash(k, 1) * max(0f, far * far - base * base))
                val br = 0.35f + 0.65f * hash(k, 3)
                val cc = mix(tint, if (hash(k, 4) < 0.5f) warm else -1, hash(k, 5) * 0.8f)
                val st = 360f * hash(k, 2) + 4f * way * sin(TAU * n * t)
                oval.set(x - r, y - r, x + r, y + r)
                for (j in 0 until 3) {
                    stroke(p, fade(cc, br * amt * (0.25f + 0.35f * j)), lw * (0.6f + 0.25f * j))
                    p.strokeCap = Paint.Cap.BUTT
                    c.drawArc(oval, st + sweep * j / 3f, sweep / 3f, false, p)
                }
                val an = Math.toRadians((st + sweep).toDouble()).toFloat()
                fill(p, fade(cc, br * amt * 1.3f)); c.drawCircle(x + r * cos(an), y + r * sin(an), lw * 0.9f, p)
            }
            fill(p, fade(-1, amt)); c.drawCircle(x, y, lw * 1.4f, p)
            true
        },
        colors = listOf(col("color", "Stars", 0xFF9CC4FF), col("color2", "Warm stars", 0xFFFFD6A0), col("sky", "Night", 0xFF060A2A)), blend = ModBlend.OVER, clip = false,
    )

    fx(
        EffectType.FREEZE_BORDER, "Freeze frame border", C,
        "A white border and cut that holds a frame.",
        listOf(amount(def = 1f), size("Border width", 0.4f), f("tilt", "Tilt", -12f, 12f, -3f, TrackHint.ANGLE, "%.0f°"), speed("Freezes / loop", 1, 4, 1),
            ch("sign", "Corner sign", 0, "Pause", "Stop", "Record", "None"), f("dim", "Dark outside", 0f, 1f, 1f, TrackHint.OPACITY), f("flash", "Flash", 0f, 1f, 1f, TrackHint.OPACITY),
        ),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val q = fr(n * t)
            val f = frame; val m = b10Min
            val on = sm(0.02f, 0.05f, q) * (1f - sm(0.88f, 0.97f, q))
            val flash = sm(0f, 0.035f, q) * (1f - sm(0.035f, 0.14f, q))
            if (on > 0.001f) {
                val al = on * cl(amt)
                val snap = sm(0.02f, 0.12f, q)
                val sc = lerp(1.08f, 0.93f, snap) - 0.025f * q
                c.save()
                c.translate(f.centerX(), f.centerY()); c.rotate(p("tilt") * snap); c.scale(sc, sc)
                val hw = f.width() / 2f; val hh = f.height() / 2f
                val bw = m * (0.025f + 0.08f * p("size"))
                val big = (w + h) * 2f
                val outer = Path(); outer.fillType = Path.FillType.EVEN_ODD
                outer.addRect(-big, -big, big, big, Path.Direction.CW); outer.addRect(-hw, -hh, hw, hh, Path.Direction.CW)
                fill(p, fade(0xB4000000.toInt(), al * p("dim"))); c.drawPath(outer, p)
                val ring = Path(); ring.fillType = Path.FillType.EVEN_ODD
                ring.addRect(-hw, -hh, hw, hh, Path.Direction.CW); ring.addRect(-hw + bw, -hh + bw, hw - bw, hh - bw, Path.Direction.CW)
                fill(p, fade(col("color"), al)); c.drawPath(ring, p)
                stroke(p, fade(0xD0000000.toInt(), al), max(1f, m * 0.008f))
                c.drawRect(-hw + bw, -hh + bw, hw - bw, hh - bw, p)
                // pause sign in the corner
                val s = m * 0.04f; val px = hw - bw - s * 2.4f; val py = -hh + bw + s * 1.7f
                val sign = i("sign"); val sc0 = col("signColor")
                if (sign != 3) { fill(p, fade(0xE0000000.toInt(), al)); c.drawCircle(px, py, s * 1.25f, p) }
                fill(p, fade(sc0, al))
                when (sign) {
                    0 -> {
                        c.drawRect(px - s * 0.55f, py - s * 0.65f, px - s * 0.15f, py + s * 0.65f, p)
                        c.drawRect(px + s * 0.15f, py - s * 0.65f, px + s * 0.55f, py + s * 0.65f, p)
                    }
                    1 -> c.drawRect(px - s * 0.55f, py - s * 0.55f, px + s * 0.55f, py + s * 0.55f, p)
                    2 -> c.drawCircle(px, py, s * 0.65f, p)
                }
                c.restore()
            }
            if (flash > 0.001f) c.drawColor(fade(-1, flash * amt * p("flash")))
            true
        },
        colors = listOf(col("color", "Border", 0xFFFFFFFF), col("signColor", "Corner sign", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false,
    )

    fx(
        EffectType.AF_BRACKETS, "Autofocus brackets", C,
        "Green focus boxes hop between spots.",
        listOf(amount(def = 1f), size("Box size", 0.45f), speed("Hop rounds / loop", 0, 4, 1), seed(), lineW(), lineSoft(),
            ch("shape", "Box shape", 0, "Brackets", "Full square", "Round", "Cross"), f("others", "Waiting points", 0f, 1f, 1f, TrackHint.OPACITY),
        ),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val b = bounds; val e = b10Elem
            val spots = 6
            fun sx(k: Int) = b.left + b.width() * (0.18f + 0.32f * (k % 3) + (hash(k, 1) - 0.5f) * 0.22f)
            fun sy(k: Int) = b.top + b.height() * (0.3f + 0.4f * (k / 3) + (hash(k, 2) - 0.5f) * 0.25f)
            val order = intArrayOf(1, 3, 2, 4, 0, 5)
            val pos = fr(n * t) * spots
            val s = if (sp == 0) 1 else pos.toInt() % spots
            val local = if (sp == 0) 0.8f else fr(pos)
            val cur = order[s]; val prev = order[(s + spots - 1) % spots]
            val green = col("color"); val shape = i("shape")
            fun brackets(x: Float, y: Float, half: Float, color: Int, width: Float) {
                stroke(p, color, width)
                when (shape) {
                    1 -> { c.drawRect(x - half, y - half, x + half, y + half, p); return }
                    2 -> { c.drawCircle(x, y, half, p); return }
                    3 -> { c.drawLine(x - half, y, x - half * 0.3f, y, p); c.drawLine(x + half * 0.3f, y, x + half, y, p); c.drawLine(x, y - half, x, y - half * 0.3f, p); c.drawLine(x, y + half * 0.3f, x, y + half, p); return }
                }
                val arm = half * 0.42f
                for (ix in -1..1 step 2) for (iy in -1..1 step 2) {
                    val qx = x + ix * half; val qy = y + iy * half
                    c.drawLine(qx, qy, qx - ix * arm, qy, p); c.drawLine(qx, qy, qx, qy - iy * arm, p)
                }
            }
            val small = e * 0.045f
            for (k in 0 until spots) if (k != cur) brackets(sx(k), sy(k), small, fade(0x99FFFFFF.toInt(), amt * p("others")), max(1f, e * 0.008f))
            val move = easeOutBack(cl(local / 0.35f))
            val x = lerp(sx(prev), sx(cur), move); val y = lerp(sy(prev), sy(cur), move)
            val lock = sm(0.3f, 0.45f, local)
            val half = e * (0.07f + 0.12f * p("size")) * (1.55f - 0.55f * lock)
            val color = if (local < 0.38f) col("search") else green
            val blink = if (local in 0.45f..0.55f) 0.45f else 1f
            brackets(x, y, half, fade(0x80000000.toInt(), amt), max(2f, e * 0.032f))
            brackets(x, y, half, fade(color, amt * blink), max(1.2f, e * 0.018f))
            fill(p, fade(color, amt)); c.drawCircle(x, y, max(1f, e * 0.012f), p)
            true
        },
        colors = listOf(col("color", "Locked", 0xFF35F06A), col("search", "Searching", 0xFFFFFFFF)), blend = ModBlend.OVER, clip = false,
    )
}
