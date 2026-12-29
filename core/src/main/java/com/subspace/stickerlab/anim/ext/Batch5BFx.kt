package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Batch 5 B: twenty light effects. Backlights are fields and drawings behind the element, sized by its
 * bounds (so they stay with it when the camera is zoomed out) and fading out smoothly over the layer.
 */

/** A light of color [c] with brightness [v] (0..1) as an overlay pixel. */
private fun Gx.glow5(c: Int, v: Float): Int = withA(c, (cl(v) * A(c) + 0.5f).toInt())

/** Adds light [c] × [k] into [o] (r, g, b, coverage). */
private fun Gx.add5(o: FloatArray, c: Int, k: Float) {
    if (k <= 0f) return
    o[0] += rf(c) * k; o[1] += gf(c) * k; o[2] += bf(c) * k; o[3] += k
}

/** The summed lights of [o] as one overlay pixel. */
private fun Gx.sum5(o: FloatArray): Int {
    if (o[3] <= 0.004f) return 0
    val hot = max(0f, o[3] - 1f) * 0.3f
    return rgb((cl(o[3]) * 255f).toInt(), o[0] / o[3] + hot, o[1] / o[3] + hot, o[2] / o[3] + hot)
}

/** A soft round spot of color [c] at ([x], [y]). */
private fun Gx.spot5(cv: Canvas, p: Paint, x: Float, y: Float, r: Float, c: Int, k: Float) {
    if (r <= 0.5f || k <= 0.004f) return
    fill(p, -1)
    p.shader = RadialGradient(x, y, r, intArrayOf(fade(c, k), fade(c, k * 0.35f), withA(c, 0)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
    cv.drawCircle(x, y, r, p)
    p.shader = null
}

/** A glowing line: wide faint halo, the color, then a hot core. */
private fun Gx.tube5(cv: Canvas, p: Paint, path: Path, c: Int, width: Float, k: Float) {
    cv.drawPath(path, stroke(p, fade(c, k * 0.14f), width * 5f))
    cv.drawPath(path, stroke(p, fade(c, k * 0.34f), width * 2.4f))
    cv.drawPath(path, stroke(p, fade(c, k), width))
    cv.drawPath(path, stroke(p, fade(mix(c, -1, 0.75f), k), width * 0.38f))
}

// ---- per-frame values shared with the GPU ports --------------------------------------------------

/** Scanner bar: the bar's position along its sweep axis (from the bounds center) and its half width. */
internal fun Gx.scanPos5(): Pair<Float, Float> {
    val swing = i("motion") == 1 && sp != 0
    val a = Math.toRadians(p("angle").toDouble())
    val ext = (abs(cos(a)).toFloat() * bounds.width() + abs(sin(a)).toFloat() * bounds.height()) / 2f
    val bw = max(2.5f, el5 * (0.04f + 0.16f * p("size")))
    val q = if (sp == 0) 0.45f else fr(sp * t + 0.33f)
    if (swing) return sin(TAU * sp * t) * (ext + bw * (2f + 6f * p("tail"))) to bw
    return (-(ext + bw * 2f) + q * 2f * (ext + bw * 2f)) to bw
}

/** Scanner bar: the way it moves along its axis (1 or -1): its trail lies behind it. */
internal fun Gx.scanDir5(): Float {
    val back = if (i("motion") == 1 && cos(TAU * sp * t) < 0f) -1f else 1f
    return if (sp < 0) -back else back
}

/** The three crossing spots: centers (x, y) and their radius. */
internal fun Gx.rgbSpots5(): FloatArray {
    val o = FloatArray(7)
    val bx = bounds.centerX(); val by = bounds.centerY()
    for (k in 0 until 3) {
        val ph = k / 3f
        val meet = 0.5f + 0.5f * cos(TAU * sp * t)
        val reach = el5 * 0.34f * (0.25f + 0.75f * (1f - meet * meet))
        val a = TAU * (ph + 0.08f) + 0.9f * sin(TAU * (sp * t + ph))
        o[k * 2] = bx + cos(a) * reach
        o[k * 2 + 1] = by + sin(a) * reach
    }
    o[6] = el5 * (0.22f + 0.3f * p("size"))
    return o
}

fun GenReg.batch5BFx() {
    val L = EffectGroup.LIGHT

    fx(
        EffectType.CANDLE_TRIO, "Candle trio glow", L,
        "Three flickering warm light pools sit low behind the element.",
        listOf(amount(def = 0.9f), size("Pool size", 0.5f), speed("Flicker", 0, 8, 2), seed(), n("count", "Candles", 1, 7, 3, TrackHint.PLAIN), f("spread", "Distance apart", 0.1f, 1f, 0.55f, TrackHint.WIDTH), scaleBy("flame", "Flame size", 0.4f, 3f)),
        field(300) {
            if (amt <= 0f) return@field null
            val el = el5; val r = el * (0.26f + 0.34f * p("size")); val cc = col("color")
            val num = i("count").coerceAtLeast(1); val mid = (num - 1) / 2f; val apart = p("spread"); val wax = col("wax")
            val xs = FloatArray(num); val ys = FloatArray(num); val fl = FloatArray(num); val lean = FloatArray(num)
            for (k in 0 until num) {
                xs[k] = bounds.centerX() + (k - mid) * el * apart
                ys[k] = bounds.bottom - el * (if (abs(k - mid) < 0.6f) 0.0f else 0.12f)
                fl[k] = 0.86f + 0.2f * tnoise(n * 2, hash(k, 1)) * (if (sp == 0) 0f else 1f)
                lean[k] = tnoise(n, hash(k, 2)) * el * 0.02f
            }
            val fh = max(4f, el * 0.1f) * p("flame")
            val o = FloatArray(4)
            FieldFn { x, y ->
                o.fill(0f)
                for (k in 0 until num) {
                    val dx = (x - xs[k]) / (r * fl[k]); val dy = (y - ys[k]) / (r * 0.85f * fl[k])
                    add5(o, cc, exp(-(dx * dx + dy * dy) * 1.7f) * 1.05f * amt * fl[k])
                    // the flame: a teardrop that leans
                    val v = (ys[k] - y) / (fh * fl[k])
                    if (v > -0.35f && v < 1.1f) {
                        val wd = fh * 0.32f * sqrt(cl((v + 0.35f) * 2f)) * cl((1.1f - v) * 1.2f)
                        val d = abs(x - xs[k] - lean[k] * v * v * 3f)
                        val cov = cl((wd - d) / max(1f, fh * 0.12f)) * amt
                        add5(o, mix(cc, -1, cl(1f - v * 0.9f)), cov * 1.4f)
                    }
                    val wx = abs(x - xs[k]); val wy = y - ys[k] - fh * 0.35f
                    if (wy > 0f && wy < fh * 1.3f && wx < fh * 0.3f) add5(o, wax, amt * 0.9f)
                }
                sum5(o)
            }
        },
        colors = listOf(col("color", "Candle light", 0xFFFFA63C), col("wax", "Candle", 0xFFF2D9A6)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.FLOOR_TILES_GLOW, "Disco floor uplight", L,
        "Colored floor tiles below light up in turns and tint the air above.",
        listOf(amount(def = 0.9f), size("Tile size", 0.4f), speed("Beats", 1, 8, 2), seed(), ch("colors", "Colors", 0, "Rainbow", "Two colors", "One color"), f("lit", "Lit tiles", 0f, 1f, 0.5f), f("air", "Glow in the air", 0f, 1f, 0.5f)),
        field(320) {
            if (amt <= 0f) return@field null
            val el = el5; val hz = bounds.bottom - bounds.height() * 0.42f
            val depth = bounds.height() * 0.55f
            val tw = 0.35f + 0.7f * p("size")
            val pal = i("colors"); val c1 = col("first"); val c2 = col("second"); val share = p("lit"); val air = p("air")
            val beat = step(n * 4); val bx = bounds.centerX()
            fun Gx.tileCol(ix: Int, iz: Int): Int = if (pal == 2 || (pal == 1 && hash(ix, iz, 100 + beat) < 0.5f)) c1 else if (pal == 1) c2 else fromHsv(floor(hash(ix, iz, 100 + beat) * 6f) / 6f, 0.85f, 1f)
            fun Gx.lit(ix: Int, iz: Int): Float = if (hash(ix, iz, 30 + beat) < share) 1f else 0.2f
            FieldFn { x, y ->
                val far = cl(1.7f - abs(x - bx) / (el * 1.5f))
                if (far <= 0f) 0 else if (y > hz + 1f) {
                    val z = depth / (y - hz)
                    val wx = (x - bx) / (y - hz) / tw
                    val wz = z / tw * 1.6f
                    val ix = floor(wx).toInt(); val iz = floor(wz).toInt()
                    val gx = fr(wx); val gz = fr(wz)
                    val edge = if (gx < 0.07f || gx > 0.93f || gz < 0.08f || gz > 0.92f) 0.3f else 1f
                    val fadeFar = cl((y - hz) / (depth * 0.35f))
                    val near = cl(1.6f - (y - hz) / (depth * 2.2f))
                    glow5(tileCol(ix, iz), lit(ix, iz) * edge * fadeFar * far * near * amt)
                } else {
                    // haze above: the tiles under this column tint the air
                    val up = cl(1f - (hz - y) / (el * 0.85f))
                    val wx = (x - bx) / (depth * 0.8f) / tw
                    val ix = floor(wx).toInt(); val f = wx - ix
                    val s = f * f * (3f - 2f * f)
                    val c = mix(tileCol(ix, 1), tileCol(ix + 1, 1), s)
                    val k = lerp(lit(ix, 1), lit(ix + 1, 1), s)
                    glow5(c, up * up * k * far * air * amt)
                }
            }
        },
        colors = listOf(col("first", "Color 1", 0xFFFF2E9A), col("second", "Color 2", 0xFF22D4FF)),
        blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.FILM_PROJECTOR_CONE, "Projector test beam", L,
        "A flickering cone of projector light with dust crosses behind.",
        listOf(amount(def = 0.8f), ang(def = 25f), f("width", "Beam width", 0f, 1f, 0.5f), speed("Flicker", 0, 8, 2), seed(), f("dust", "Dust", 0f, 1f, 0.45f), f("away", "Projector distance", 0.4f, 2.2f, 1.25f, TrackHint.WIDTH)),
        field(320) {
            if (amt <= 0f) return@field null
            val el = el5; val away = p("away"); val share = p("dust"); val a = Math.toRadians(p("angle").toDouble()); val ax = cos(a).toFloat(); val ay = sin(a).toFloat()
            val ox = bounds.centerX() - ax * el * away; val oy = bounds.centerY() - ay * el * away
            val spread = 0.18f + 0.38f * p("width"); val cc = col("color")
            val st = step(n * 12)
            val flick = if (sp == 0) 1f else 0.82f + 0.3f * hash(st, 5, 1)
            val dc = max(3f, el * 0.085f)
            FieldFn { x, y ->
                val dx = x - ox; val dy = y - oy
                val al = dx * ax + dy * ay; val ac = -dx * ay + dy * ax
                if (al <= 0f) 0 else {
                    val half = al * spread + el * 0.03f
                    val q = abs(ac) / half
                    if (q >= 1.2f) 0 else {
                        val cone = cl((1.2f - q) * 2.2f) * cl(al / (el * 0.3f)) * cl(1.6f - al / (el * 2.2f))
                        val ray = 0.75f + 0.45f * noise(ac / half * 6f + 11f, st * 0.7f, 8)
                        // dust: specks that drift down the beam by whole cell rows per loop
                        val dgx = al / dc - sp * t * 4f; val dgy = ac / dc
                        var ix = floor(dgx).toInt(); val iy = floor(dgy).toInt()
                        val fx0 = dgx - ix; val fy0 = dgy - iy
                        val per = max(1, abs(sp) * 4)
                        ix = ((ix % per) + per) % per
                        val px = 0.2f + 0.6f * hash(ix, iy, 2); val py = 0.2f + 0.6f * hash(ix, iy, 3)
                        val d = hypot(fx0 - px, fy0 - py)
                        val dust = if (hash(ix, iy, 4) < share) cl((0.17f - d) * 9f) else 0f
                        val core = cl(1f - q)
                        glow5(mix(cc, -1, cl(core * 0.4f + dust)), (cone * (0.42f * ray + 0.22f * core) + dust * cone * 0.9f) * flick * amt)
                    }
                }
            }
        },
        colors = listOf(col("color", "Beam", 0xFFDCE8FF)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.NEON_BACKBOARD, "Neon sign backboard", L,
        "Glowing tube arcs and dashes blink on the wall behind.",
        listOf(amount(def = 1f), size("Sign size", 0.5f), speed("Blinks", 0, 8, 2), seed(), n("dashes", "Dashes", 0, 32, 12, TrackHint.PLAIN), scaleBy("thick", "Tube thickness", 0.4f, 2.5f), n("spin", "Turns / loop", -4, 4, 0)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val el = el5; val r = el * (0.56f + 0.18f * p("size")); val bx = bounds.centerX(); val by = bounds.centerY()
            val cs = intArrayOf(col("first"), col("second"), col("third"))
            val wd = max(1.2f, el * 0.024f) * p("thick"); val dashes = i("dashes"); val spin = i("spin")
            val st = if (sp == 0) 0 else step(n * 3)
            fun on(k: Int) = if (sp == 0) 1f else if ((k + st) % 3 == 2) 0.22f else 1f
            spot5(c, p, bx, by, r * 1.5f, cs[0], 0.22f * amt)
            val path = Path()
            c.save()
            if (spin != 0) c.rotate(360f * fr(spin * t), bx, by)
            // two sets of arcs, an outer and an inner one
            val box = RectF(bx - r, by - r, bx + r, by + r)
            for (k in 0 until 3) {
                path.reset(); path.addArc(box, 150f + k * 120f, 78f)
                tube5(c, p, path, cs[k], wd, on(k) * amt)
            }
            val box2 = RectF(bx - r * 1.2f, by - r * 1.2f, bx + r * 1.2f, by + r * 1.2f)
            for (k in 0 until 2) {
                path.reset(); path.addArc(box2, 200f + k * 180f, 50f)
                tube5(c, p, path, cs[(k + 1) % 3], wd * 0.8f, on(k + 1) * amt)
            }
            // dashes around the outside
            for (k in 0 until dashes) {
                val a = TAU * (k + 0.5f) / dashes
                val r0 = r * 1.3f; val r1 = r * (1.44f + 0.08f * (k % 2))
                path.reset()
                path.moveTo(bx + cos(a) * r0, by + sin(a) * r0)
                path.lineTo(bx + cos(a) * r1, by + sin(a) * r1)
                tube5(c, p, path, cs[k % 3], wd * 0.75f, on(k) * amt)
            }
            c.restore()
            true
        },
        colors = listOf(col("first", "Tube 1", 0xFFFF2E9A), col("second", "Tube 2", 0xFF22E4FF), col("third", "Tube 3", 0xFFFFD422)),
        blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.SPARKLER_LOOPS, "Sparkler writing", L,
        "A sparkler draws loops of fading sparks around the element.",
        listOf(amount(def = 1f), n("loops", "Curls", 2, 9, 5, TrackHint.PLAIN), f("trail", "Trail length", 0.1f, 1f, 0.7f), speed("Rounds", 1, 4, 1), seed(), scaleBy("wide", "Path size", 0.3f, 1.7f), scaleBy("curl", "Curl size", 0f, 3f), scaleBy("thick", "Line thickness", 0.4f, 3f)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val el = el5; val bx = bounds.centerX(); val by = bounds.centerY()
            val rx = bounds.width() * 0.52f * p("wide"); val ry = bounds.height() * 0.52f * p("wide"); val curl = p("curl")
            val lo = i("loops"); val cc = col("color")
            val head = t * n + 0.1f
            val len = p("trail") * 0.75f
            fun px(q: Float) = bx + cos(TAU * q) * rx + cos(TAU * q * (lo + 1)) * el * 0.14f * curl
            fun py(q: Float) = by + sin(TAU * q) * ry + sin(TAU * q * (lo + 1)) * el * 0.14f * curl
            val wd = max(1f, el * 0.018f) * p("thick")
            val count = 90
            val drawn = ownTrail(c, count, wd * 3f, fade(cc, amt)) { f, o -> o.set(px(head - len * f), py(head - len * f)) }
            for (k in count downTo 1) {
                val f = k.toFloat() / count
                val q0 = head - len * f; val q1 = head - len * (k - 1) / count
                val life = (1f - f) * (1f - f) * 0.9f + 0.1f * (1f - f)
                if (!drawn) c.drawLine(px(q0), py(q0), px(q1), py(q1), stroke(p, fade(cc, life * amt * 0.35f), wd * 3.5f))
                if (!drawn) c.drawLine(px(q0), py(q0), px(q1), py(q1), stroke(p, fade(mix(cc, -1, 1f - f), life * amt), wd * (1.2f - f * 0.6f)))
                // sparks that fall off the line
                val sx = (hash(k, 3) - 0.5f) * el * 0.16f * f; val sy = (hash(k, 4) - 0.5f) * el * 0.12f * f + f * f * el * 0.09f
                if (hash(k, 5) < 0.55f) c.drawCircle(px(q0) + sx, py(q0) + sy, wd * 0.6f * (1f - f * 0.6f), fill(p, fade(mix(cc, -1, 0.3f), (1f - f) * amt)))
            }
            val hx = px(head); val hy = py(head)
            spot5(c, p, hx, hy, el * 0.2f, cc, 0.9f * amt)
            val st = step(n * 24)
            for (k in 0 until 16) {
                val a = TAU * (k + hash(k, st, 1)) / 16f
                val r0 = el * 0.025f; val r1 = r0 + el * (0.04f + 0.13f * hash(k, st, 2) * hash(k, st, 2))
                c.drawLine(hx + cos(a) * r0, hy + sin(a) * r0, hx + cos(a) * r1, hy + sin(a) * r1, stroke(p, fade(mix(cc, -1, 0.5f), amt), max(0.7f, wd * 0.45f)))
            }
            c.drawCircle(hx, hy, wd * 1.6f, fill(p, fade(-1, amt)))
            true
        },
        colors = listOf(col("color", "Sparks", 0xFFFFC14A)), blend = ModBlend.OVER, clip = false,
    )

    fx(
        EffectType.KALEIDO_LIGHT, "Kaleido light", L,
        "Mirrored colored light patches turn behind the element.",
        listOf(amount(def = 0.85f), n("sides", "Mirrors", 3, 12, 6, TrackHint.PLAIN), size("Reach", 0.5f), speed("Turns", -4, 4, 1), seed(), ch("shape", "Patches", 0, "Diamonds", "Circles", "Squares"), scaleBy("patch", "Patch size", 0.4f, 3f)),
        field(280) {
            if (amt <= 0f) return@field null
            val el = el5; val bx = bounds.centerX(); val by = bounds.centerY()
            val sides = i("sides"); val reach = el * (0.75f + 0.8f * p("size"))
            val shape = i("shape"); val patch = p("patch")
            val rot = 2f * sp * t / sides
            val cs = intArrayOf(col("first"), col("second"), col("third"))
            val pr = FloatArray(6); val pa = FloatArray(6); val ps = FloatArray(6)
            for (k in 0 until 6) {
                pr[k] = 0.2f + 0.14f * k + 0.08f * sin(TAU * (sp * t + hash(k, 1)))
                pa[k] = 0.1f + 0.8f * hash(k, 2) + 0.2f * sin(TAU * (sp * t + hash(k, 3)))
                ps[k] = 0.1f + 0.07f * hash(k, 4)
                ps[k] *= patch
            }
            val o = FloatArray(4)
            FieldFn { x, y ->
                val dx = x - bx; val dy = y - by
                val r = sqrt(dx * dx + dy * dy) / reach
                if (r >= 1.1f) 0 else {
                    var s = fr(turnsOf(dy, dx) - rot) * sides
                    s = 1f - abs(fr(s / 2f) * 2f - 1f)
                    // the wedge unrolled: angle across (0..1 between two mirrors), radius outward
                    val wa = s * TAU / sides
                    val ux = cos(wa) * r; val uy = sin(wa) * r
                    o.fill(0f)
                    for (k in 0 until 6) {
                        val a = pa[k] * TAU / sides
                        val qx = ux - cos(a) * pr[k]; val qy = uy - sin(a) * pr[k]
                        val d = when (shape) { 1 -> sqrt(qx * qx + qy * qy) * 1.2f; 2 -> max(abs(qx), abs(qy)) * 1.3f; else -> abs(qx) + abs(qy) } / ps[k]
                        add5(o, cs[k % 3], cl((1f - d) * 2.5f) * 0.75f + exp(-d * d) * 0.2f)
                    }
                    val k = cl((1.1f - r) * 2.2f) * amt
                    o[0] *= k; o[1] *= k; o[2] *= k; o[3] *= k
                    sum5(o)
                }
            }
        },
        colors = listOf(col("first", "Light 1", 0xFFFF3D7F), col("second", "Light 2", 0xFF3DD6FF), col("third", "Light 3", 0xFFFFD83D)),
        blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.CAUSTIC_FLOOR, "Caustic ring floor", L,
        "A wavering net of pool light lies on the floor under the element.",
        listOf(amount(def = 0.9f), size("Pool size", 0.5f), speed("Waves", 0, 6, 1), seed(), scaleBy("net", "Net size", 0.4f, 3f), f("ring", "Pool rim", 0f, 1f, 0.65f), f("flat", "Seen from above", 0.1f, 1f, 0.34f, TrackHint.ANGLE)),
        field(340) {
            if (amt <= 0f) return@field null
            val el = el5; val bx = bounds.centerX(); val fy = bounds.bottom - bounds.height() * 0.06f
            val rx = el * (0.7f + 0.6f * p("size")); val cc = col("color")
            val cs = max(3f, rx * 0.2f) * p("net"); val flat = p("flat"); val rim = p("ring"); val cell = 0.4f * (flat / 0.34f)
            val a = TAU * sp * t
            FieldFn { x, y ->
                val dx = (x - bx) / rx; val dy = (y - fy) / (rx * flat)
                val r = sqrt(dx * dx + dy * dy)
                if (r >= 1.15f) 0 else {
                    val u0 = (x - bx) / cs; val v0 = (y - fy) / (cs * cell)
                    val wx = u0 + sin(v0 * 1.3f + a) * 0.35f + sin(v0 * 0.7f - a + 2f) * 0.2f
                    val wy = v0 + sin(u0 * 1.1f - a) * 0.35f + sin(u0 * 0.6f + a + 1f) * 0.2f
                    val v = vor(wx, wy, 1f)
                    val net = cl(1f - v[1] * 3.2f)
                    val ring = cl(1f - abs(r - 0.93f - 0.04f * sin(a)) * 12f)
                    val k = cl((1.12f - r) * 3.5f)
                    glow5(mix(cc, -1, net * net * 0.7f + ring * 0.4f), ((0.16f + 0.95f * net * net) * k + ring * rim) * amt)
                }
            }
        },
        colors = listOf(col("color", "Water light", 0xFF35D0E8)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.LASER_FAN_BACK, "Laser fan", L,
        "Thin beams fan out from behind and sweep like a concert rig.",
        listOf(amount(def = 1f), n("beams", "Beams", 3, 15, 8, TrackHint.PLAIN), f("spread", "Spread", 20f, 180f, 130f, TrackHint.ANGLE), speed("Sweeps", 0, 6, 1), ang("angle", "Direction", 0f), f("height", "Source height", -0.2f, 1.2f, 0.22f), scaleBy("thick", "Beam thickness", 0.4f, 4f)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val el = el5
            val v = seen ?: frame
            val ox = bounds.centerX(); val oy = bounds.bottom - bounds.height() * p("height")
            val len = hypot(max(ox - v.left, v.right - ox), max(oy - v.top, v.bottom - oy)) + el
            val beams = i("beams"); val spread = Math.toRadians(p("spread").toDouble()).toFloat()
            val c1 = col("first"); val c2 = col("second")
            val wd = max(0.8f, el * 0.01f) * p("thick"); val lean = Math.toRadians(p("angle").toDouble()).toFloat()
            val path = Path()
            val sweep = if (sp == 0) 0f else sin(TAU * sp * t)
            val open = if (sp == 0) 1f else 0.8f + 0.2f * cos(TAU * sp * t)
            for (k in 0 until beams) {
                val f = k / (beams - 1f) - 0.5f
                val a = -PIF / 2f + f * spread * open + sweep * 0.3f * (if (k % 2 == 0) 1f else -1f) + lean
                val cc = if (k % 2 == 0) c1 else c2
                // a faint cone of haze round a thin hard core
                for (j in 0..1) {
                    val half = (if (j == 0) 0.035f else 0.013f) * p("thick")
                    path.reset()
                    path.moveTo(ox, oy)
                    path.lineTo(ox + cos(a - half) * len, oy + sin(a - half) * len)
                    path.lineTo(ox + cos(a + half) * len, oy + sin(a + half) * len)
                    path.close()
                    c.drawPath(path, fill(p, fade(cc, (if (j == 0) 0.12f else 0.22f) * amt)))
                }
                c.drawLine(ox, oy, ox + cos(a) * len, oy + sin(a) * len, stroke(p, fade(cc, amt), wd))
                c.drawLine(ox, oy, ox + cos(a) * len, oy + sin(a) * len, stroke(p, fade(mix(cc, -1, 0.8f), amt), wd * 0.4f))
            }
            spot5(c, p, ox, oy, el * 0.45f, mix(c1, c2, 0.5f), 0.8f * amt)
            true
        },
        colors = listOf(col("first", "Beam 1", 0xFF35FF6E), col("second", "Beam 2", 0xFF37A8FF)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.SCANNER_BAR, "Scanner bar light", L,
        "A bright bar passes over the element, lighting what it crosses.",
        listOf(amount(def = 1f), size("Bar width", 0.4f), ang(def = 0f), speed("Passes", -8, 8, 1), ch("motion", "Moves", 0, "One way", "Back and forth"), scaleBy("tail", "Trail length", 0f, 3f), f("dim", "Darken the rest", 0f, 1f, 0.3f)),
        recolor {
            if (amt <= 0f) return@recolor null
            val (pos, bw) = scanPos5()
            val a = Math.toRadians(p("angle").toDouble()); val ax = cos(a).toFloat(); val ay = sin(a).toFloat()
            val bx = bounds.centerX(); val by = bounds.centerY()
            val cc = col("color"); val k = cl(amt); val dir = scanDir5(); val dark = p("dim"); val tail = max(0.01f, bw * 3f * p("tail"))
            val line = max(2f, bw * 0.55f)
            PixFn { c, x, y ->
                val d = ((x + 0.5f - bx) * ax + (y + 0.5f - by) * ay - pos) * dir
                val z = d / bw
                val band = exp(-z * z * 1.6f)
                val trail = if (d < 0f) exp(d / tail) else 0f
                val core = cl(1f - abs(d) / (bw * 0.22f))
                val scan = if (fr(((x + 0.5f - bx) * ax + (y + 0.5f - by) * ay) / line) < 0.4f) 1f else 0f
                val dim = 1f - dark * k * (1f - band) * (1f - trail)
                val l = lum(c)
                val g = (band * 0.85f + trail * (0.2f + 0.25f * scan)) * k
                val wh = core * k
                rgb(
                    A(c),
                    rf(c) * dim + rf(cc) * g * (0.35f + 0.65f * l) + wh * 0.8f,
                    gf(c) * dim + gf(cc) * g * (0.35f + 0.65f * l) + wh * 0.8f,
                    bf(c) * dim + bf(cc) * g * (0.35f + 0.65f * l) + wh * 0.8f,
                )
            }
        },
        colors = listOf(col("color", "Light", 0xFF4DF6FF)),
    )

    fx(
        EffectType.HOLO_PEDESTAL, "Holo pedestal", L,
        "Rings of light stacked under the element like a projector base.",
        listOf(amount(def = 1f), size("Base width", 0.5f), n("rings", "Rings", 2, 6, 3, TrackHint.PLAIN), speed("Rise", -4, 4, 1), n("dots", "Sparks", 0, 50, 14, TrackHint.PLAIN), f("cone", "Light cone", 0f, 1f, 0.5f), f("high", "Ring height", 0.05f, 1.2f, 0.34f, TrackHint.WIDTH)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val el = el5; val bx = bounds.centerX()
            val base = bounds.bottom + el * 0.1f
            val rx = bounds.width() * (0.45f + 0.35f * p("size")); val ry = rx * 0.24f
            val cc = col("color"); val rings = i("rings"); val high = p("high")
            val path = Path()
            // the cone of light going up from the emitter
            path.moveTo(bx - rx * 0.55f, base)
            path.lineTo(bx - rx * 1.15f, bounds.top + bounds.height() * 0.15f)
            path.lineTo(bx + rx * 1.15f, bounds.top + bounds.height() * 0.15f)
            path.lineTo(bx + rx * 0.55f, base); path.close()
            fill(p, -1)
            p.shader = android.graphics.LinearGradient(bx, base, bx, bounds.top, fade(cc, p("cone") * amt), withA(cc, 0), Shader.TileMode.CLAMP)
            c.drawPath(path, p); p.shader = null
            // the device: two solid discs and a bright lens
            val o = RectF(bx - rx, base - ry * 0.6f, bx + rx, base + ry * 1.4f)
            c.drawOval(o, fill(p, fade(mix(cc, 0xFF000000.toInt(), 0.82f), amt)))
            o.offset(0f, -ry * 0.55f)
            c.drawOval(o, fill(p, fade(mix(cc, 0xFF000000.toInt(), 0.62f), amt)))
            c.drawOval(o, stroke(p, fade(cc, amt), max(1f, el * 0.014f)))
            c.drawOval(RectF(bx - rx * 0.55f, base - ry * 0.7f, bx + rx * 0.55f, base + ry * 0.45f), fill(p, fade(mix(cc, -1, 0.55f), amt)))
            val wd = max(1f, el * 0.016f)
            for (k in 0 until rings) {
                val f = fr((k + 0.5f) / rings + sp * t / rings.toFloat())
                val y = base - ry * 0.4f - f * el * high
                val s = 1.08f - 0.25f * f
                val a = cl(f * 6f) * cl((1f - f) * 2.5f) * amt
                val e = RectF(bx - rx * s, y - ry * s, bx + rx * s, y + ry * s)
                c.drawOval(e, stroke(p, fade(cc, a * 0.3f), wd * 3.5f))
                c.drawOval(e, stroke(p, fade(mix(cc, -1, 0.4f), a), wd))
            }
            for (k in 0 until i("dots")) {
                val f = fr(hash(k, 1) + (if (sp == 0) 0 else sp) * t)
                val x = bx + (hash(k, 2) - 0.5f) * rx * 1.7f
                c.drawCircle(x, base - f * el * 0.8f, max(0.8f, el * 0.012f), fill(p, fade(mix(cc, -1, 0.5f), sin(PIF * f) * amt)))
            }
            true
        },
        colors = listOf(col("color", "Hologram", 0xFF38C8FF)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.THREE_POINT_LIGHT, "Studio three point", L,
        "Key, fill and rim light that circle the element together.",
        listOf(amount(def = 0.9f), size("Roundness", 0.5f), ang(def = -135f), speed("Turns", -4, 4, 1), f("amb", "Base light", 0f, 0.8f, 0.16f), scaleBy("fillk", "Fill strength", 0f, 3f), scaleBy("rimk", "Rim strength", 0f, 3f)),
        pass {
            if (amt <= 0f) return@pass null
            val bev = threeBevel5(); val az = Math.toRadians(p("angle").toDouble()).toFloat() + TAU * sp * t
            val key = col("key"); val fil = col("fill"); val rim = col("rim"); val k = cl(amt); val amb = p("amb"); val fk = p("fillk"); val rk = p("rimk")
            val kx = cos(az); val ky = sin(az); val fx0 = cos(az + 2.2f); val fy0 = sin(az + 2.2f); val rx0 = cos(az - 2.5f); val ry0 = sin(az - 2.5f)
            PassFn { src, dst ->
                val d = Px.distance(src, w, h, cap = bev + 2f)
                val hg = Px.blur(FloatArray(d.size) { val q = cl(d[it] / bev); sqrt(1f - (1f - q) * (1f - q)) }, w, h, max(1, (bev * 0.08f).toInt()))
                for (y in 0 until h) for (x in 0 until w) {
                    val i = y * w + x; val s = src[i]; if (A(s) == 0) continue
                    var nx = (hg[y * w + max(0, x - 1)] - hg[y * w + min(w - 1, x + 1)]) * bev * 0.5f
                    var ny = (hg[max(0, y - 1) * w + x] - hg[min(h - 1, y + 1) * w + x]) * bev * 0.5f
                    val l = sqrt(nx * nx + ny * ny + 1f)
                    nx /= l; ny /= l
                    val nz = 1f / l
                    val dk = max(0f, (nx * kx + ny * ky) * 0.8f + nz * 0.6f)
                    val df = max(0f, (nx * fx0 + ny * fy0) * 0.9f + nz * 0.35f) * fk
                    var dr = cl(nx * rx0 + ny * ry0) * cl((1f - nz) * 1.6f)
                    dr *= sqrt(dr)
                    dr *= rk
                    var sp0 = max(0f, nx * kx * 0.46f + ny * ky * 0.46f + nz * 0.89f)
                    sp0 *= sp0; sp0 *= sp0; sp0 *= sp0; sp0 *= sp0
                    val spc = sp0 * 0.3f
                    val r = rf(s) * (amb + 0.85f * dk * rf(key) + 0.5f * df * rf(fil)) + dr * rf(rim) * 1.4f + spc * rf(key)
                    val g = gf(s) * (amb + 0.85f * dk * gf(key) + 0.5f * df * gf(fil)) + dr * gf(rim) * 1.4f + spc * gf(key)
                    val b = bf(s) * (amb + 0.85f * dk * bf(key) + 0.5f * df * bf(fil)) + dr * bf(rim) * 1.4f + spc * bf(key)
                    dst[i] = rgb(A(s), lerp(rf(s), r, k), lerp(gf(s), g, k), lerp(bf(s), b, k))
                }
            }
        },
        colors = listOf(col("key", "Key light", 0xFFFFE2B8), col("fill", "Fill light", 0xFF5C86D8), col("rim", "Rim light", 0xFFB8FFF4)),
    )

    fx(
        EffectType.RGB_SPOTS, "Chromatic spotlight", L,
        "Red, green and blue spots cross on the element and mix to white.",
        listOf(amount(def = 0.95f), size("Spot size", 0.4f), speed("Crossings", 0, 6, 1), f("dark", "Light around the spots", 0f, 1f, 0.14f), f("edge", "Soft edge", 0.02f, 1f, 0.12f, TrackHint.SOFTNESS)),
        recolor {
            if (amt <= 0f) return@recolor null
            val s = rgbSpots5(); val r = s[6]; val k = cl(amt); val edge = max(1f, r * p("edge")); val dark = p("dark")
            val c1 = col("first"); val c2 = col("second"); val c3 = col("third")
            val v = FloatArray(3)
            PixFn { c, x, y ->
                for (j in 0 until 3) {
                    val d = hypot(x + 0.5f - s[j * 2], y + 0.5f - s[j * 2 + 1])
                    v[j] = cl((r - d) / edge + 0.5f) * (1f - 0.25f * cl(d / r))
                }
                val base = 0.25f + 0.75f * lum(c)
                fun ch(src: Float, q: Float) = lerp(src, src * dark + q * (0.55f * base + 0.6f * src), k)
                rgb(A(c), ch(rf(c), v[0] * rf(c1) + v[1] * rf(c2) + v[2] * rf(c3)), ch(gf(c), v[0] * gf(c1) + v[1] * gf(c2) + v[2] * gf(c3)), ch(bf(c), v[0] * bf(c1) + v[1] * bf(c2) + v[2] * bf(c3)))
            }
        },
        colors = listOf(col("first", "Spot 1", 0xFFFF0000), col("second", "Spot 2", 0xFF00FF00), col("third", "Spot 3", 0xFF0000FF)),
    )

    fx(
        EffectType.GLYPH_HALO, "Matrix glyph halo", L,
        "Small glowing symbols stream upward behind the element.",
        listOf(amount(def = 1f), size("Symbol size", 0.4f), f("density", "Density", 0.2f, 1f, 0.7f), speed("Climbs", 1, 6, 1), seed(), ch("set", "Symbols", 0, "Matrix", "Binary", "Numbers", "Letters", "Dots and stars"), ch("way", "Runs", 0, "Up", "Down"), f("glow", "Glow behind", 0f, 1f, 0.3f)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val el = el5; val bx = bounds.centerX(); val by = bounds.centerY()
            val size = max(6f, el * (0.08f + 0.07f * p("size")))
            val cw = size * 0.95f
            val rx = el * 0.9f; val ry = el * 0.95f
            val cols = (rx / cw).toInt().coerceIn(2, 16)
            val cc = col("color")
            val glyphs = when (i("set")) { 1 -> "01"; 2 -> "0123456789"; 3 -> "ABCDEFGHJKLMNPRSTUVWXYZ"; 4 -> "•*+·°"; else -> "01ｱｲｳｴｵｶｷｸｹｺ+*=<>:#$%&ΞΨΦΔ" }
            val down = i("way") == 1
            val st = step(n * 8)
            spot5(c, p, bx, by, el * 0.95f, cc, p("glow") * amt)
            for (i in -cols..cols) {
                if (hash(i, 1) > p("density")) continue
                val x = bx + i * cw
                val side = abs(i * cw) / rx
                if (side >= 1f) continue
                val half = ry * sqrt(1f - side * side * 0.7f)
                val span = half * 2f
                val tail = 5 + (hash(i, 2) * 6f).toInt()
                for (s in 0 until 2) {
                    val head = fr(hash(i, 3) + s * 0.5f + n * t)
                    for (k in 0 until tail) {
                        val q = fr(head - k * size * 1.05f / span)
                        val y = if (down) by - half + q * span else by + half - q * span
                        val a = cl((1f - k.toFloat() / tail) * 1.5f) * cl(q * 5f) * cl((1f - q) * 5f) * cl((1f - side) * 3f) * amt
                        if (a < 0.03f) continue
                        val g = glyphs[(hash(i * 31 + k, s, 10 + if (hash(i, k) < 0.4f) st else 0) * glyphs.length).toInt().coerceIn(0, glyphs.length - 1)].toString()
                        text(c, p, g, x, y, size, fade(if (k == 0) mix(cc, -1, 0.8f) else cc, a), mono = true)
                    }
                }
            }
            true
        },
        colors = listOf(col("color", "Glyphs", 0xFF38FF7A)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.PORTAL_SWIRL_LIGHT, "Portal swirl light", L,
        "A spiral of light turns behind the element like an opening gate.",
        listOf(amount(def = 1f), size("Gate size", 0.5f), n("arms", "Arms", 2, 8, 4, TrackHint.PLAIN), speed("Turns", -6, 6, 1), seed(), f("twist", "Twist", -5f, 5f, 1.9f), scaleBy("ring", "Rim light", 0f, 2f), scaleBy("rough", "Roughness", 0f, 2.5f)),
        field(320) {
            if (amt <= 0f) return@field null
            val el = el5; val bx = bounds.centerX(); val by = bounds.centerY()
            val rr = el * (0.68f + 0.35f * p("size")) * (1f + 0.04f * sin(TAU * 2 * n * t))
            val twist = p("twist"); val rimk = p("ring"); val rough = p("rough"); val arms = i("arms"); val c1 = col("inner"); val c2 = col("outer")
            val spin = sp * t
            FieldFn { x, y ->
                val dx = x - bx; val dy = y - by
                val r = sqrt(dx * dx + dy * dy) / rr
                if (r >= 1.35f) 0 else {
                    val an = turnsOf(dy, dx)
                    val lr = ln(max(r, 0.06f))
                    val wob = noise(cos(TAU * (an + lr * 0.3f)) * 2f + lr * 3f + 7f, sin(TAU * (an + lr * 0.3f)) * 2f + 7f, 4)
                    var arm = 0.5f + 0.5f * cos(TAU * (an * arms + lr * twist - spin) + wob * 3.5f * rough)
                    arm *= arm; arm *= arm
                    val fine = 0.5f + 0.5f * cos(TAU * (an * arms * 3 + lr * 4f - spin * 2f) + wob * 6f * rough)
                    val disc = cl((1f - r) * 4f)
                    val ring = exp(-(r - 1f) * (r - 1f) * 90f) * rimk
                    val v = disc * (0.18f + arm * 0.95f + fine * fine * 0.18f) * cl(r * 2.2f) + ring * (0.6f + 0.5f * arm) + cl(1.35f - r) * arm * 0.25f
                    val c = mix(mix(c1, c2, cl(r * 1.15f - 0.2f)), -1, cl(ring * arm + arm * arm * 0.3f - 0.15f))
                    glow5(c, v * amt)
                }
            }
        },
        colors = listOf(col("inner", "Core", 0xFFFFD27A), col("outer", "Rim", 0xFF8A3CFF)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.FLASH_BURSTS, "Paparazzi flashes", L,
        "Camera flashes pop at random spots around the element.",
        listOf(amount(def = 1f), n("count", "Cameras", 3, 16, 9, TrackHint.PLAIN), size("Flash size", 0.4f), speed("Shots", 1, 6, 1), seed(), n("points", "Star points", 4, 14, 6, TrackHint.PLAIN), scaleBy("spread", "Distance", 0f, 1.6f)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val el = el5; val bx = bounds.centerX(); val by = bounds.centerY()
            val count = i("count"); val points = i("points"); val wide = p("spread"); val cc = col("color")
            val path = Path()
            var drew = false
            for (k in 0 until count) {
                val ph = fr(n * t + (k + 0.5f * hash(k, 1)) / count)
                if (ph > 0.42f) continue
                val v = exp(-ph * 7f) * cl(ph * 30f + 0.4f) * amt
                val an = TAU * (k * 0.618f + hash(k, 2) * 0.2f)
                val d = el * (0.55f + 0.35f * hash(k, 3)) * wide
                val x = bx + cos(an) * d; val y = by + sin(an) * d * 0.85f
                val r = el * (0.14f + 0.22f * p("size")) * (0.7f + 0.6f * hash(k, 4)) * (0.75f + ph)
                spot5(c, p, x, y, r * 1.6f, cc, v * 0.75f)
                // the lens star
                for (j in 0 until points) {
                    val a = TAU * j / points + hash(k, 5)
                    val len = r * (if (j % (points / 2) == 0) 1.7f else 1f)
                    val wd = r * 0.07f
                    path.reset()
                    path.moveTo(x + cos(a) * len, y + sin(a) * len)
                    path.lineTo(x - sin(a) * wd, y + cos(a) * wd)
                    path.lineTo(x + sin(a) * wd, y - cos(a) * wd)
                    path.close()
                    c.drawPath(path, fill(p, fade(-1, v)))
                }
                c.drawCircle(x, y, r * 0.2f, fill(p, fade(-1, cl(v * 1.4f))))
                drew = true
            }
            drew
        },
        colors = listOf(col("color", "Flash tint", 0xFFD8E6FF)), blend = ModBlend.OVER, clip = false,
    )

    fx(
        EffectType.GLASS_SPILL, "Stained floor spill", L,
        "Colored glass light spills in slanted patches across and behind.",
        listOf(amount(def = 0.85f), ang("slant", "Slant", 28f), size("Window size", 0.5f), speed("Drift", 0, 4, 1), seed(), ch("shape", "Window", 0, "Arched", "Square", "Round"), f("vivid", "Color strength", 0f, 1f, 0.82f, TrackHint.SATURATION), b("split", "Split panes", true)),
        field(320) {
            if (amt <= 0f) return@field null
            val el = el5; val bx = bounds.centerX(); val by = bounds.centerY()
            val sl = kotlin.math.tan(Math.toRadians(p("slant").coerceIn(-70f, 70f).toDouble())).toFloat()
            val pane = max(4f, el * (0.24f + 0.2f * p("size")))
            val drift = if (sp == 0) 0f else sin(TAU * sp * t) * pane * 0.35f
            val shape = i("shape"); val vivid = p("vivid"); val split = p("split") > 0.5f
            val hx = pane * 2.5f; val hy = pane * 3f
            FieldFn { x, y ->
                val wy = y - by
                val wx = x - bx - drift + wy * sl
                // an arched window: two rectangular lights side by side
                val ax = abs(wx)
                val top = -hy * 0.55f - (if (shape == 1) 1f else sqrt(max(0f, 1f - (ax / hx) * (ax / hx)))) * pane
                val soft = max(1f, pane * 0.12f)
                val cov = if (shape == 2) cl((hx - sqrt(ax * ax + wy * wy)) / soft) else cl((hx - ax) / soft) * cl((wy - top) / soft) * cl((hy * 0.75f - wy) / (pane * 1.2f))
                if (cov <= 0f) 0 else {
                    val gx = wx / pane; val gy = wy / (pane * 0.95f)
                    val off = if ((floor(gx).toInt() and 1) == 0) 0f else 0.5f
                    val ix = floor(gx).toInt(); val iy = floor(gy + off).toInt()
                    val qx = fr(gx); val qy = fr(gy + off)
                    // diagonal lead lines split every pane in two
                    val flip = hash(ix, iy, 1) < 0.5f
                    val dg = if (flip) qx - qy else qx + qy - 1f
                    val half = if (split && dg > 0f) 1 else 0
                    val lead = min(min(qx, 1f - qx), min(qy, 1f - qy)) * pane < max(1f, pane * 0.05f) || split && abs(dg) * pane * 0.707f < max(0.7f, pane * 0.03f)
                    val hue = floor(hash(ix * 2 + half, iy, 2) * 7f) / 7f
                    val c = fromHsv(hue, vivid, 1f)
                    val ripple = 0.82f + 0.3f * noise(wx / (pane * 0.3f), wy / (pane * 0.3f), 6)
                    glow5(c, if (lead) 0.12f * cov * amt else cov * ripple * amt * 0.82f)
                }
            }
        },
        blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.TESLA_ARCS, "Tesla glow arcs", L,
        "Branching violet arcs jump from the outline and vanish.",
        listOf(amount(def = 1f), n("arcs", "Arcs", 3, 14, 9, TrackHint.PLAIN), size("Reach", 0.5f), speed("Zaps", 1, 8, 2), seed(), scaleBy("jag", "Jaggedness", 0f, 3f), scaleBy("thick", "Arc thickness", 0.4f, 3f), f("from", "Starts at", 0f, 0.8f, 0.4f, TrackHint.WIDTH)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val el = el5; val bx = bounds.centerX(); val by = bounds.centerY()
            val rx = bounds.width() * p("from"); val ry = bounds.height() * p("from"); val jag = p("jag")
            val arcs = i("arcs"); val cc = col("color")
            val reach = el * (0.22f + 0.45f * p("size"))
            val wd = max(1.1f, el * 0.022f) * p("thick")
            val path = Path(); val br = Path()
            spot5(c, p, bx, by, el * 0.85f, cc, 0.4f * amt)
            val st = step(n * 6)
            for (k in 0 until arcs) {
                val cyc = fr(n * t + hash(k, 1))
                if (cyc > 0.78f) continue
                val born = (floor(n * t + hash(k, 1)).toInt()) % n
                val an = TAU * (k + hash(k, born, 2)) / arcs
                val x0 = bx + cos(an) * rx; val y0 = by + sin(an) * ry
                val dir = an + (hash(k, born, 3) - 0.5f) * 0.9f
                val len = reach * (0.6f + 0.6f * hash(k, born, 4)) * cl(cyc * 6f + 0.3f)
                path.reset(); path.moveTo(x0, y0); br.reset()
                val segs = 8
                for (s in 1..segs) {
                    val f = s.toFloat() / segs
                    val off = (hash(k * 17 + s, st, 5) - 0.5f) * len * 0.3f * (1f - f * 0.4f) * jag
                    val x = x0 + cos(dir) * len * f - sin(dir) * off
                    val y = y0 + sin(dir) * len * f + cos(dir) * off
                    path.lineTo(x, y)
                    if (s == 3 || s == 5) {
                        val bd = dir + (if (s == 3) 0.85f else -0.75f)
                        br.moveTo(x, y)
                        var qx = x; var qy = y
                        for (j in 1..3) {
                            qx += cos(bd + (hash(k * 17 + s, st, 10 + j) - 0.5f) * 1.6f) * len * 0.12f
                            qy += sin(bd + (hash(k * 17 + s, st, 10 + j) - 0.5f) * 1.6f) * len * 0.12f
                            br.lineTo(qx, qy)
                        }
                    }
                }
                val a = (1f - cyc / 0.78f * 0.45f) * amt
                tube5(c, p, path, cc, wd, a)
                tube5(c, p, br, cc, wd * 0.55f, a * 0.85f)
                spot5(c, p, x0, y0, el * 0.09f, cc, a)
            }
            true
        },
        colors = listOf(col("color", "Arc color", 0xFF9B5CFF)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.LIGHTHOUSE_BACK, "Lighthouse sweep back", L,
        "A turning beam swings behind the element once or twice a loop.",
        listOf(amount(def = 0.95f), f("width", "Beam width", 0f, 1f, 0.45f), size("Length", 0.5f), speed("Turns", -4, 4, 1), n("beams", "Beams", 1, 8, 2, TrackHint.PLAIN), f("other", "Other beams", 0f, 1f, 0.55f).shownWhen { it("beams") > 1.5f }, f("lamp", "Lamp glow", 0f, 1f, 0.6f)),
        field(320) {
            if (amt <= 0f) return@field null
            val el = el5; val bx = bounds.centerX(); val by = bounds.centerY()
            val len = el * (1.3f + 1.8f * p("size")); val wdt = 0.035f + 0.11f * p("width")
            val cc = col("color")
            val turn = sp * t + 0.93f
            val glow = el * 0.62f; val beams = i("beams"); val other = p("other"); val lamp = p("lamp")
            FieldFn { x, y ->
                val dx = x - bx; val dy = y - by
                val r = sqrt(dx * dx + dy * dy)
                val an = turnsOf(dy, dx)
                // the beams, every one but the first weaker
                var v = 0f
                for (k in 0 until beams) {
                    var d = an - turn - k / beams.toFloat()
                    d -= floor(d + 0.5f)
                    val q = abs(d) / wdt
                    if (q < 1.6f) v += (cl(1.25f - q * q) * 0.8f + cl(1f - q * 3f) * 0.35f) * (if (k == 0) 1f else other)
                }
                v *= cl(1.15f - r / len) * cl(r / (el * 0.2f))
                val halo = exp(-(r / glow) * (r / glow) * 2f) * lamp
                glow5(mix(cc, -1, cl(halo * 0.9f + v * 0.3f)), (v + halo) * amt)
            }
        },
        colors = listOf(col("color", "Beam", 0xFFFFF0B4)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.BLACK_SUN_CORONA, "Black sun corona", L,
        "A black disc with a ragged white corona behind the element.",
        listOf(amount(def = 1f), size("Disc size", 0.5f), f("flare", "Flare length", 0f, 1f, 0.55f), speed("Boil", 0, 6, 1), seed(), f("streams", "Streamers", 0.5f, 9f, 3.2f), scaleBy("ring", "Bright ring", 0f, 2f)),
        field(360) {
            if (amt <= 0f) return@field null
            val el = el5; val bx = bounds.centerX(); val by = bounds.centerY()
            val rr = el * (0.55f + 0.18f * p("size")); val reach = rr * (0.2f + 0.8f * p("flare"))
            val freq = p("streams"); val ringk = p("ring"); val disc = withA(col("disc"), (cl(amt) * 255f).toInt())
            val cc = col("color"); val a = TAU * sp * t
            val ox = cos(a) * 0.8f; val oy = sin(a) * 0.8f
            FieldFn { x, y ->
                val dx = x - bx; val dy = y - by
                val r = sqrt(dx * dx + dy * dy)
                if (r > rr + reach * 3f) 0 else {
                    val px = dx / max(r, 1e-3f); val py = dy / max(r, 1e-3f)
                    val long = noise(px * freq + 9f + ox, py * freq + 9f + oy, 2)
                    val fine = noise(px * 11f + 30f - oy, py * 11f + 30f + ox, 7)
                    val len = reach * (0.18f + 2.2f * long * long * long + 0.6f * fine * fine)
                    val q = (r - rr) / len
                    val cor = if (q < 0f) 1f else exp(-q * 2.2f)
                    val soft = max(1f, el * 0.012f)
                    if (r < rr - soft) disc else {
                        val edge = cl((r - rr) / soft + 0.5f)
                        val rimk = exp(-abs(r - rr) / (rr * 0.05f)) * ringk
                        val c = mix(cc, -1, cl(rimk + cor * cor * 0.6f))
                        val lit = glow5(c, (cor * (0.55f + 0.5f * fine) + rimk) * amt)
                        mix(disc, lit, edge)
                    }
                }
            }
        },
        colors = listOf(col("color", "Corona", 0xFFFFE6C8), col("disc", "Disc", 0xFF050408)), blend = ModBlend.BEHIND, clip = false,
    )

    fx(
        EffectType.PRISM_STREAKS, "Prism caustic streaks", L,
        "Short rainbow streaks slide across behind the element.",
        listOf(amount(def = 0.95f), ang(def = -28f), size("Streak size", 0.45f), speed("Slides", -4, 4, 1), seed(), scaleBy("row", "Streak thickness", 0.4f, 3f), f("vivid", "Color strength", 0f, 1f, 0.9f, TrackHint.SATURATION), f("reach", "Reach", 0.6f, 2.5f, 1.45f, TrackHint.WIDTH)),
        field(360) {
            if (amt <= 0f) return@field null
            val el = el5; val bx = bounds.centerX(); val by = bounds.centerY()
            val a = Math.toRadians(p("angle").toDouble()); val ax = cos(a).toFloat(); val ay = sin(a).toFloat()
            val row = max(4f, el * 0.15f) * p("row"); val vivid = p("vivid"); val reach = p("reach"); val per = el * (0.7f + 0.5f * p("size")); val half = 0.2f + 0.16f * p("size")
            val spin = sp * t
            FieldFn { x, y ->
                val dx = x - bx; val dy = y - by
                val far = cl((reach - sqrt(dx * dx + dy * dy) / el) * 1.8f)
                if (far <= 0f) 0 else {
                    val u0 = dx * ax + dy * ay; val v0 = -dx * ay + dy * ax
                    val j = floor(v0 / row).toInt()
                    val q = fr(u0 / per - spin * (if (hash(j, 1) < 0.25f) 2f else 1f) + hash(j, 2))
                    val s = (q - 0.5f) / (half * (0.7f + 0.6f * hash(j, 3)))
                    val acr = abs(v0 / row - j - 0.5f - (hash(j, 4) - 0.5f) * 0.3f) * 2f
                    if (abs(s) >= 1f || acr >= 1f) 0 else {
                        val prof = 1f - s * s
                        val across = cl(1f - acr / (0.25f + 0.65f * prof))
                        val c = fromHsv((s + 1f) * 0.42f, vivid, 1f)
                        glow5(mix(c, -1, cl(across * prof - 0.7f) * 1.5f), cl(across * 1.8f) * sqrt(prof) * far * amt)
                    }
                }
            }
        },
        blend = ModBlend.BEHIND, clip = false,
    )
}

/** Three point light: how far the rounding reaches in from the edge. */
internal fun Gx.threeBevel5() = max(3f, el5 * (0.06f + 0.2f * p("size")))
