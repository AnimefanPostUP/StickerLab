package com.subspace.stickerlab.anim

import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Batch 10, set B: tracking and motion looks, and cartoon reactions. The passes' per-frame values
 * come from a b10... function, which the GPU port (GpuBatch10_B.kt) reads too.
 */

/** A heart's signed distance (negative inside): its tip at 0,0, about 1.2 wide and 1.1 tall, y up. */
internal fun b10Heart(x0: Float, y: Float): Float {
    val x = abs(x0)
    if (x + y > 1f) return sqrt((x - 0.25f) * (x - 0.25f) + (y - 0.75f) * (y - 0.75f)) - 0.35355f
    val h = 0.5f * max(x + y, 0f)
    val d = min(x * x + (y - 1f) * (y - 1f), (x - h) * (x - h) + (y - h) * (y - h))
    return sqrt(d) * sign(x - y)
}

// ---- per-frame values ------------------------------------------------------------------------------

/** Slow motion: travel x, y per unit of swing, lag (loop parts), phase, strength. */
internal fun Gx.b10Slowmo(): FloatArray {
    val a = Math.toRadians(p("angle").toDouble()).toFloat()
    val d = (0.08f + 0.4f * p("travel")) * b10Elem
    val out = FloatArray(33)
    for (j in 0 until 16) {
        val s = sin(TAU * sp * (t - (0.04f + 0.2f * p("trail")) * j / 15f))
        out[j * 2] = cos(a) * d * s; out[j * 2 + 1] = sin(a) * d * s
    }
    out[32] = amt
    return out
}

internal fun Gx.b10Bullet(): FloatArray {
    val q = fr(n * t + 0.2f)
    val a = Math.toRadians(p("angle").toDouble()).toFloat()
    val e = b10Elem
    val env = sm(0f, 0.12f, q) * (1f - sm(0.88f, 1f, q))
    return floatArrayOf(
        cx, cy, cos(a), sin(a),
        (-0.95f + 2f * q) * e, e, env, amt,
        max(1f, e * 0.022f), p("freeze") * amt, 0f, 0f,
    )
}

/** Reverse echo: 4 ghosts, farthest first, as scale, angle, shift, opacity. */
internal fun Gx.b10Echo(): FloatArray {
    val out = FloatArray(20)
    val a = Math.toRadians(p("angle").toDouble()).toFloat()
    val q = FloatArray(4) { fr(it / 4f - sp * t + 0.06f) }
    q.sortDescending()
    for (j in 0 until 4) {
        out[j * 4] = 1f + q[j] * (0.15f + 0.6f * p("spread"))
        out[j * 4 + 1] = -0.45f * q[j] * p("spin")
        out[j * 4 + 2] = q[j] * 0.45f * b10Elem
        out[j * 4 + 3] = sm(0f, 0.12f, q[j]) * (1f - q[j] * 0.85f) * amt * 0.85f
    }
    out[16] = cos(a); out[17] = sin(a); out[18] = max(3f, b10Elem * 0.05f)
    out[19] = fr(sp * t * 4f)
    return out
}

internal fun Gx.b10Diopter(): FloatArray {
    val a = Math.toRadians(p("angle").toDouble()).toFloat()
    val m = b10Min
    return floatArrayOf(
        frame.centerX(), frame.centerY(), cos(a), sin(a),
        (p("offset") - 0.5f) * m * 0.8f + 0.04f * m * sin(TAU * sp * t), max(1f, (0.01f + 0.2f * p("soft")) * m),
        amt * 0.07f * m, amt,
    )
}

/** Jaw drop: stretch, shake, split line, element size, lines' opacity, jitter step, width. */
internal fun Gx.b10Jaw(): FloatArray {
    val q = fr(n * t)
    val drop = if (q < 0.04f) 0f else easeOutBack(cl((q - 0.04f) / 0.14f)) * (1f - sm(0.8f, 0.96f, q))
    val e = b10Elem
    return floatArrayOf(
        drop * amt * 0.75f, drop * amt * 0.028f * e * sin(TAU * 14f * n * t), bounds.top + bounds.height() * 0.55f, e,
        cl(drop) * amt, floor(fr(n * t) * 20f), max(1f, e * 0.017f), bounds.height().coerceAtLeast(1f),
    )
}

internal fun Gx.b10Rage(): FloatArray {
    val b = bounds; val e = b10Elem
    val throb = 0.5f + 0.5f * sin(TAU * 3f * n * t)
    val q = fr(2f * n * t)
    return floatArrayOf(
        b.left + b.width() * 0.84f, b.top + b.height() * 0.13f, e * (0.12f + 0.035f * throb), amt * (0.5f + 0.25f * throb),
        b.left + b.width() * 0.17f, b.top + b.height() * 0.22f, e * (0.075f + 0.02f * (1f - throb)), max(1f, b.height()),
        e * (-0.02f + 0.24f * q), b.top + b.height() * (0.34f - 0.22f * q), e * (0.055f + 0.055f * q), sm(0f, 0.12f, q) * (1f - sm(0.6f, 1f, q)) * amt,
    )
}

/** Lovestruck: the bounce (lift, squash) and 7 hearts as x, y (the tip), size, opacity. */
internal fun Gx.b10Love(): FloatArray {
    val out = FloatArray(32)
    val e = b10Elem; val b = bounds
    val hop = if (sp == 0) 0f else abs(sin(PIF * 2f * n * t))
    out[0] = hop * amt * 0.16f * e
    out[1] = max(0f, 1f - hop / 0.35f) * 0.14f * amt * (if (sp == 0) 0f else 1f)
    for (k in 0 until 7) {
        val q = fr(n * t + k / 7f + hash(k, 1) * 0.08f)
        val side = if (k % 2 == 0) -1f else 1f
        out[4 + k * 4] = b.centerX() + side * e * (0.3f + 0.24f * hash(k, 2)) + e * 0.05f * sin(TAU * (q * 2f + hash(k, 3)))
        out[5 + k * 4] = b.top + b.height() * 0.55f - q * b.height() * 0.75f
        out[6 + k * 4] = e * (0.09f + 0.07f * hash(k, 4)) * (0.5f + 0.5f * easeOutBack(cl(q / 0.3f)))
        out[7 + k * 4] = sm(0f, 0.12f, q) * (1f - sm(0.65f, 1f, q)) * cl(amt * 1.4f)
    }
    return out
}

internal fun GenReg.batch10BFx() {
    val C = ModGroup.CAMERA
    val R = ModGroup.REACTION

    fx(
        ModType.FACE_DETECT_BOX, "Face detect box", C,
        "A yellow tracking square follows and snaps to the element.",
        listOf(amount(def = 1f), size("Box padding", 0.3f), speed("Searches / loop", 1, 4, 1), lineW(), lineSoft()),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val q = fr(n * t)
            val e = b10Elem
            val side = e * (0.9f + 0.4f * p("size"))
            val lock = easeOutBack(cl((q - 0.38f) / 0.14f)) * (1f - sm(0.86f, 1f, q))
            // searching: a smaller square roaming about; locked: the element, followed with a slight lag
            val sx = bounds.centerX() + e * 0.3f * sin(TAU * q * 2f + 1f)
            val sy = bounds.centerY() + e * 0.22f * sin(TAU * q * 3f + 2.5f)
            val x = lerp(sx, bounds.centerX() + e * 0.012f * sin(TAU * 5f * n * t), lock)
            val y = lerp(sy, bounds.centerY() + e * 0.012f * cos(TAU * 3f * n * t), lock)
            val half = lerp(side * (0.3f + 0.06f * sin(TAU * q * 6f)), side / 2f, lock)
            val yellow = col("color")
            val locked = lock > 0.9f
            val lw = max(1f, e * 0.012f)
            val al = amt * (if (!locked && (q * 24f).toInt() % 2 == 0) 0.65f else 1f)
            stroke(p, fade(0x70000000, al), lw * 2.4f); c.drawRect(x - half, y - half, x + half, y + half, p)
            stroke(p, fade(yellow, al), lw); c.drawRect(x - half, y - half, x + half, y + half, p)
            val tick = half * 0.14f
            c.drawLine(x, y - half, x, y - half + tick, p); c.drawLine(x, y + half, x, y + half - tick, p)
            c.drawLine(x - half, y, x - half + tick, y, p); c.drawLine(x + half, y, x + half - tick, y, p)
            stroke(p, fade(yellow, al), lw * 2.6f)
            val arm = half * 0.3f
            for (ix in -1..1 step 2) for (iy in -1..1 step 2) {
                val qx = x + ix * half; val qy = y + iy * half
                c.drawLine(qx, qy, qx - ix * arm, qy, p); c.drawLine(qx, qy, qx, qy - iy * arm, p)
            }
            val ts = max(6f, e * 0.09f)
            val label = if (locked) "LOCKED 98%" else "SEARCHING..."
            val tw = ts * 0.33f * label.length
            fill(p, fade(yellow, al)); c.drawRect(x - half, y - half - ts * 1.25f, x - half + tw * 2f, y - half, p)
            text(c, p, label, x - half + tw, y - half - ts * 0.62f, ts, fade(0xFF201800.toInt(), al), mono = true)
            true
        },
        colors = listOf(col("color", "Box", 0xFFFFD60A)), blend = ModBlend.OVER, clip = false,
    )

    fx(
        ModType.SLOWMO_SMEAR, "Slow motion smear", C,
        "The element glides from side to side, trailing a smooth smear.",
        listOf(amount(def = 0.85f), f("travel", "Travel", 0f, 1f, 0.4f, TrackHint.WIDTH), f("trail", "Trail length", 0f, 1f, 0.55f, TrackHint.WIDTH), ang(def = 0f), speed("Glides / loop", 1, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = b10Slowmo()
            PassFn { src, dst ->
                val acc = B10Acc()
                for (y in 0 until h) for (x in 0 until w) {
                    val px = x + 0.5f; val py = y + 0.5f
                    acc.clear()
                    for (j in 1 until 16) acc.add(sample(src, px - v[j * 2], py - v[j * 2 + 1]), (1f - j / 17f) / 8f)
                    val ta = min(1f, acc.a * 1.3f) * v[32] * 0.9f
                    val k = if (acc.a > 1e-4f) ta / acc.a else 0f
                    val s = sample(src, px - v[0], py - v[1]); val al = A(s) / 255f * (1f - 0.12f * v[32])
                    dst[y * w + x] = b10Out(
                        rf(s) * al + acc.r * k * (1f - al), gf(s) * al + acc.g * k * (1f - al), bf(s) * al + acc.b * k * (1f - al),
                        al + ta * (1f - al),
                    )
                }
            }
        },
        clip = false,
    )

    fx(
        ModType.BULLET_FREEZE, "Bullet freeze", C,
        "Time stops while a bullet crosses, leaving ripples in the air.",
        listOf(amount(def = 0.8f), ang(def = -8f), f("freeze", "Frozen tint", 0f, 1f, 0.6f), speed("Shots / loop", 1, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = b10Bullet(); val cc = col("color")
            val e = v[5]; val wd = v[8]
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val px = x + 0.5f; val py = y + 0.5f
                    val al0 = (px - v[0]) * v[2] + (py - v[1]) * v[3]
                    val ac = -(px - v[0]) * v[3] + (py - v[1]) * v[2]
                    var ox = 0f; var oy = 0f; var light = 0f
                    for (j in 0 until 5) {
                        val du = al0 - (v[4] - e * (0.11f + 0.17f * j))
                        val ex = du * 3f
                        val len = max(1e-3f, sqrt(ex * ex + ac * ac))
                        val dd = (len - e * (0.15f + 0.085f * j)) / (wd * 1.8f)
                        if (abs(dd) > 2.5f) continue
                        val band = kotlin.math.exp(-dd * dd) * (1f - j / 6f) * v[6]
                        val push = band * v[7] * e * 0.06f * (if (dd < 0f) -1f else 1f)
                        ox += ex / len * push; oy += ac / len * push
                        light += band
                    }
                    val s = sample(src, px - ox * v[2] + oy * v[3], py - ox * v[3] - oy * v[2])
                    val al = A(s) / 255f
                    val l = lum(s); val fz = v[9] * v[6]
                    var r = lerp(rf(s), l * 0.75f + 0.05f, fz) * al
                    var g = lerp(gf(s), l * 0.9f + 0.08f, fz) * al
                    var b = lerp(bf(s), l * 1.1f + 0.14f, fz) * al
                    var a = al
                    val li = cl(light * 0.6f * v[7])
                    r = r * (1f - li) + rf(cc) * li; g = g * (1f - li) + gf(cc) * li; b = b * (1f - li) + bf(cc) * li
                    a = a + li * (1f - a)
                    // the bullet: a brass capsule with a pointed nose
                    val du = al0 - v[4]
                    val half = e * 0.07f; val rr = e * 0.038f
                    val taper = if (du > 0f) rr * sqrt(max(0f, 1f - du / (half * 1.4f))) else rr
                    val cov = cl(min(taper - abs(ac), min(du + half, half * 1.4f - du)) + 0.5f) * v[6]
                    if (cov > 0f) {
                        val shade = 0.75f - ac / rr * 0.35f
                        val band = if (du < -half * 0.55f) 0.6f else 1f
                        r = r * (1f - cov) + cl(0.95f * shade * band) * cov
                        g = g * (1f - cov) + cl(0.7f * shade * band) * cov
                        b = b * (1f - cov) + cl(0.28f * shade * band) * cov
                        a = a + cov * (1f - a)
                    }
                    dst[y * w + x] = b10Out(r, g, b, a)
                }
            }
        },
        colors = listOf(col("color", "Ripples", 0xFFD8F0FF)), clip = false,
    )

    fx(
        ModType.REVERSE_ECHO, "Reverse echo", C,
        "Ghost copies rewind from outside and collapse into the element.",
        listOf(amount(def = 0.85f), f("spread", "Spread", 0f, 1f, 0.55f, TrackHint.WIDTH), f("spin", "Unwinding", 0f, 1f, 0.5f), ang(def = -150f), speed("Rewinds / loop", 0, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = b10Echo(); val tint = col("color")
            val cs = FloatArray(4) { cos(-v[it * 4 + 1]) / v[it * 4] }
            val sn = FloatArray(4) { sin(-v[it * 4 + 1]) / v[it * 4] }
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val px = x + 0.5f; val py = y + 0.5f
                    val stripe = if (fr(py / v[18] + v[19]) < 0.3f) 0.35f else 1f
                    var r = 0f; var g = 0f; var b = 0f; var a = 0f
                    for (j in 0 until 4) {
                        val op = v[j * 4 + 3]
                        if (op <= 0f) continue
                        val dx = px - cx - v[16] * v[j * 4 + 2]; val dy = py - cy - v[17] * v[j * 4 + 2]
                        val c = sample(src, cx + dx * cs[j] - dy * sn[j], cy + dx * sn[j] + dy * cs[j])
                        val al = A(c) / 255f * op * stripe
                        if (al <= 0f) continue
                        val l = 0.45f + 0.75f * lum(c)
                        r = cl(rf(tint) * l) * al + r * (1f - al)
                        g = cl(gf(tint) * l) * al + g * (1f - al)
                        b = cl(bf(tint) * l) * al + b * (1f - al)
                        a = al + a * (1f - al)
                    }
                    val s = src[y * w + x]; val al = A(s) / 255f
                    dst[y * w + x] = b10Out(rf(s) * al + r * (1f - al), gf(s) * al + g * (1f - al), bf(s) * al + b * (1f - al), al + a * (1f - al))
                }
            }
        },
        colors = listOf(col("color", "Ghost", 0xFF66E0FF)), clip = false,
    )

    fx(
        ModType.DIOPTER_BLUR, "Split diopter blur", C,
        "A soft diagonal boundary with sharp and blurred sides.",
        listOf(amount(def = 0.8f), ang(def = 25f), f("offset", "Position", 0f, 1f, 0.5f), soft(0.25f), speed("Drifts / loop", 0, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = b10Diopter()
            PassFn { src, dst ->
                val acc = B10Acc()
                for (y in 0 until h) for (x in 0 until w) {
                    val px = x + 0.5f; val py = y + 0.5f
                    val d = (px - v[0]) * v[2] + (py - v[1]) * v[3] - v[4]
                    val wt = sm(-v[5], v[5], d)
                    val seam = max(0f, 1f - abs(d) / (v[5] * 1.5f))
                    val rb = v[6] * wt
                    // the glass edge: a faint double image and a bright streak along the boundary
                    val gx = v[2] * v[6] * seam * 1.3f; val gy = v[3] * v[6] * seam * 1.3f
                    acc.clear()
                    for (i in 0 until 24) {
                        val rr = sqrt((i + 0.5f) / 24f) * rb; val an = i * 2.399963f
                        val gh = if (i % 4 == 0) 1f else 0f
                        acc.add(b10Smp(src, px + cos(an) * rr + gx * gh, py + sin(an) * rr + gy * gh), 1f / 24f)
                    }
                    if (acc.a <= 0.002f) continue
                    val shine = seam * seam * 0.2f * v[7]
                    dst[y * w + x] = b10Out(acc.r + shine * (acc.a - acc.r), acc.g + shine * (acc.a - acc.g), acc.b + shine * (acc.a - acc.b), acc.a)
                }
            }
        },
        clip = false,
    )

    fx(
        ModType.SHOCK_JAW_DROP, "Shocked jaw drop", R,
        "The element stretches downward as lines shake out.",
        listOf(amount(def = 0.85f), speed("Shocks / loop", 1, 4, 1), seed()),
        pass {
            if (amt <= 0f) return@pass null
            val v = b10Jaw(); val cc = col("color"); val e = v[3]
            val seg = FloatArray(48)
            for (j in 0 until 12) {
                val a = PIF * (0.86f + 1.28f * j / 11f)
                val jit = hash(j, v[5].toInt())
                val r0 = e * (0.6f + 0.06f * jit); val r1 = r0 + e * (0.1f + 0.1f * hash(j, 3)) * v[4]
                seg[j * 4] = cx + cos(a) * r0; seg[j * 4 + 1] = cy + sin(a) * r0
                seg[j * 4 + 2] = cx + cos(a) * r1; seg[j * 4 + 3] = cy + sin(a) * r1
            }
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val px = x + 0.5f; val py = y + 0.5f
                    var sx = px - v[1]; var sy = py
                    if (py > v[2]) {
                        sy = v[2] + (py - v[2]) / (1f + v[0])
                        val k = cl((sy - v[2]) / (v[7] * 0.45f))
                        sx = cx + (sx - cx) * (1f + 0.3f * v[0] * sin(PIF * min(1f, k * 0.8f)))
                    }
                    val s = sample(src, sx, sy)
                    var d = 1e9f
                    for (j in 0 until 12) {
                        val ax = seg[j * 4]; val ay = seg[j * 4 + 1]
                        val bx = seg[j * 4 + 2] - ax; val by = seg[j * 4 + 3] - ay
                        val k = cl(((px - ax) * bx + (py - ay) * by) / max(1e-3f, bx * bx + by * by))
                        val qx = px - ax - bx * k; val qy = py - ay - by * k
                        d = min(d, qx * qx + qy * qy)
                    }
                    val line = cl(v[6] - sqrt(d) + 0.5f) * v[4]
                    val al = A(s) / 255f
                    if (al <= 0f && line <= 0f) continue
                    dst[y * w + x] = b10Out(
                        rf(s) * al * (1f - line) + rf(cc) * line, gf(s) * al * (1f - line) + gf(cc) * line,
                        bf(s) * al * (1f - line) + bf(cc) * line, al + line * (1f - al),
                    )
                }
            }
        },
        colors = listOf(col("color", "Lines", 0xFF16161C)), clip = false,
    )

    fx(
        ModType.BLUSH_STEAM, "Blushing steam", R,
        "Pink cheeks and little steam puffs rising.",
        listOf(amount(def = 0.9f), size("Cheek size", 0.5f), speed("Puffs / loop", 1, 4, 2), seed()),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val b = bounds; val e = b10Elem
            val cheek = col("color")
            val beat = 0.85f + 0.15f * sin(TAU * sp * t)
            val rx = e * (0.09f + 0.09f * p("size"))
            for (side in 0 until 2) {
                val x = b.left + b.width() * (if (side == 0) 0.24f else 0.76f); val y = b.top + b.height() * 0.63f
                c.save(); c.scale(1f, 0.62f, x, y)
                p.reset(); p.isAntiAlias = true
                p.shader = RadialGradient(x, y, rx * 1.3f, intArrayOf(fade(cheek, amt * beat), fade(cheek, amt * beat * 0.8f), withA(cheek, 0)), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
                c.drawCircle(x, y, rx * 1.3f, p); p.shader = null
                c.restore()
                stroke(p, fade(0xFFD8285A.toInt(), amt), max(1f, e * 0.012f))
                for (k in -1..1) {
                    val lx = x + k * rx * 0.45f
                    c.drawLine(lx + rx * 0.12f, y - rx * 0.28f, lx - rx * 0.12f, y + rx * 0.28f, p)
                }
            }
            for (k in 0 until 4) {
                val side = if (k % 2 == 0) -1f else 1f
                val q = fr(sp * t * 0.5f * 2f + k * 0.27f)
                val a = sm(0f, 0.15f, q) * (1f - sm(0.55f, 1f, q)) * amt
                if (a <= 0.01f) continue
                val x = b.centerX() + side * (b.width() * 0.26f + e * 0.1f * q) + e * 0.035f * sin(TAU * (q * 2f + hash(k, 1)))
                val y = b.top + b.height() * 0.16f - q * e * 0.34f
                val s = e * (0.2f + 0.2f * q)
                c.saveLayerAlpha(x - s, y - s, x + s, y + s, (255 * cl(a)).toInt())
                stroke(p, 0xFF8C93A8.toInt(), max(1.2f, e * 0.025f)); cloud(c, p, x, y, s)
                fill(p, -1); cloud(c, p, x, y, s)
                c.restore()
            }
            true
        },
        colors = listOf(col("color", "Cheeks", 0xFFFF4F86)), blend = ModBlend.OVER, clip = false,
    )

    fx(
        ModType.RAGE_VEINS, "Rage veins", R,
        "Red tint, throbbing marks and puff clouds.",
        listOf(amount(def = 0.85f), speed("Fuming / loop", 1, 4, 1)),
        pass {
            if (amt <= 0f) return@pass null
            val v = b10Rage(); val cc = col("color")
            val b = bounds
            // the four bowed strokes of a comic anger mark: distance to them
            fun vein(px: Float, py: Float, x: Float, y: Float, s: Float): Float {
                val qx = abs(px - x) - s; val qy = abs(py - y) - s
                if (qx > s * 0.2f || qy > s * 0.2f) return 1e9f
                val ex = min(qx, 0f); val ey = min(qy, 0f)
                val d = abs(sqrt(ex * ex + ey * ey) - s * 0.74f)
                val o = max(max(qx, qy), 0f)
                return sqrt(d * d + o * o)
            }
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val px = x + 0.5f; val py = y + 0.5f
                    val s = src[y * w + x]; val al = A(s) / 255f
                    val tint = v[3] * (1f - 0.55f * cl((py - b.top) / v[7]))
                    var r = lerp(rf(s), rf(cc) * (0.5f + 0.55f * lum(s)), tint) * al
                    var g = lerp(gf(s), gf(cc) * (0.5f + 0.55f * lum(s)), tint) * al
                    var bl = lerp(bf(s), bf(cc) * (0.5f + 0.55f * lum(s)), tint) * al
                    var a = al
                    // puffs shooting out of both sides
                    val pr = v[10]
                    var pd = 1e9f
                    for (side in 0 until 2) {
                        val sg = if (side == 0) -1f else 1f
                        val ex = (if (side == 0) b.left - v[8] else b.right + v[8])
                        val d0 = sqrt((px - ex) * (px - ex) + (py - v[9]) * (py - v[9])) - pr
                        val d1 = sqrt((px - ex - sg * pr) * (px - ex - sg * pr) + (py - v[9] + pr * 0.45f) * (py - v[9] + pr * 0.45f)) - pr * 0.75f
                        val d2 = sqrt((px - ex - sg * pr * 0.8f) * (px - ex - sg * pr * 0.8f) + (py - v[9] - pr * 0.6f) * (py - v[9] - pr * 0.6f)) - pr * 0.6f
                        pd = min(pd, min(d0, min(d1, d2)))
                    }
                    val line = max(1f, pr * 0.16f)
                    val pc = cl(0.5f - pd + line) * v[11]
                    if (pc > 0f) {
                        val white = cl(0.5f - pd)
                        r = r * (1f - pc) + lerp(0.5f, 0.97f, white) * pc
                        g = g * (1f - pc) + lerp(0.45f, 0.95f, white) * pc
                        bl = bl * (1f - pc) + lerp(0.5f, 0.96f, white) * pc
                        a = a + pc * (1f - a)
                    }
                    for (m in 0 until 2) {
                        val mx = v[m * 4]; val my = v[m * 4 + 1]; val ms = v[m * 4 + 2]
                        val d = vein(px, py, mx, my, ms)
                        if (d > ms) continue
                        val edge = cl(ms * 0.29f - d + 0.5f)
                        if (edge <= 0f) continue
                        val core = cl(ms * 0.17f - d + 0.5f)
                        r = r * (1f - edge) + lerp(1f, 0.85f, core) * edge
                        g = g * (1f - edge) + lerp(0.92f, 0.04f, core) * edge
                        bl = bl * (1f - edge) + lerp(0.9f, 0.08f, core) * edge
                        a = a + edge * (1f - a)
                    }
                    dst[y * w + x] = b10Out(r, g, bl, a)
                }
            }
        },
        colors = listOf(col("color", "Flush", 0xFFFF2A1A)), clip = false,
    )

    fx(
        ModType.JOY_TEARS, "Tears of joy spray", R,
        "Streams of tears shooting sideways.",
        listOf(amount(def = 0.9f), size("Reach", 0.5f), speed("Gushes / loop", 1, 4, 2), seed()),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val b = bounds; val e = b10Elem
            val water = col("color")
            val reach = e * (0.3f + 0.4f * p("size"))
            val wob = sin(TAU * sp * 3f * t)
            val path = Path()
            for (sd in 0 until 2) {
                val side = if (sd == 0) -1f else 1f
                val x0 = b.centerX() + side * b.width() * 0.2f; val y0 = b.top + b.height() * 0.44f
                val x1 = x0 + side * reach * 0.55f; val y1 = y0 - reach * (0.55f + 0.06f * wob)
                val x2 = x0 + side * reach * 1.15f; val y2 = y0 + reach * (0.3f + 0.04f * wob)
                val wd = e * 0.055f
                // a fan of water that widens toward its end
                path.reset()
                path.moveTo(x0, y0 - wd * 0.25f)
                path.quadTo(x1, y1 - wd, x2 + side * wd * 0.8f, y2 - wd * 0.6f)
                path.quadTo(x2, y2 + wd, x2 - side * wd * 1.2f, y2 + wd * 0.2f)
                path.quadTo(x1, y1 + wd * 1.4f, x0, y0 + wd * 0.35f)
                path.close()
                fill(p, fade(water, amt)); c.drawPath(path, p)
                stroke(p, fade(0xFF1668C8.toInt(), amt), max(1f, e * 0.012f)); c.drawPath(path, p)
                // foam streaks running down the stream
                stroke(p, fade(-1, amt * 0.9f), max(1f, e * 0.016f))
                for (k in 0 until 4) {
                    val q = fr(sp * t + k / 4f + sd * 0.13f)
                    fun bx(f: Float) = (1f - f) * (1f - f) * x0 + 2f * f * (1f - f) * x1 + f * f * x2
                    fun by(f: Float) = (1f - f) * (1f - f) * y0 + 2f * f * (1f - f) * y1 + f * f * y2
                    val f1 = min(1f, q + 0.14f)
                    c.drawLine(bx(q), by(q), bx(f1), by(f1), p)
                }
                // drops flung off the end
                for (k in 0 until 6) {
                    val q = fr(sp * t + hash(k, sd) )
                    val vx = side * reach * (0.15f + 0.45f * hash(k, sd + 2))
                    val x = x2 + vx * q
                    val y = y2 - reach * (0.35f * hash(k, sd + 4)) * q * 4f * (1f - q) + reach * 0.55f * q * q
                    val r = e * (0.018f + 0.02f * hash(k, sd + 6)) * (1f - 0.4f * q)
                    val a = (1f - sm(0.7f, 1f, q)) * sm(0f, 0.1f, q) * amt
                    fill(p, fade(water, a)); c.drawCircle(x, y, r, p)
                    stroke(p, fade(0xFF1668C8.toInt(), a), max(1f, e * 0.008f)); c.drawCircle(x, y, r, p)
                    fill(p, fade(-1, a)); c.drawCircle(x - r * 0.3f, y - r * 0.3f, r * 0.3f, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Tears", 0xFF62C6FF)), blend = ModBlend.OVER, clip = false,
    )

    fx(
        ModType.SWEAT_FLOOD, "Nervous sweat flood", R,
        "Many drops sliding down with a shake.",
        listOf(amount(def = 0.9f), n("count", "Drops", 4, 40, 16, TrackHint.PLAIN), speed("Slides / loop", 1, 4, 1), seed()),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val b = bounds; val e = b10Elem
            val water = col("color")
            val cnt = i("count")
            val shake = e * 0.014f * sin(TAU * 13f * t)
            val path = Path()
            for (k in 0 until cnt) {
                val q = fr(sp * t + hash(k, 1))
                val x = b.left + b.width() * (0.04f + 0.92f * fr(k * 0.618f + 0.1f * hash(k, 2))) + shake * (if (k % 2 == 0) 1f else -1f)
                val y = b.top + b.height() * (0.02f + 0.45f * hash(k, 3)) + q * q * b.height() * 0.55f
                val r = e * (0.022f + 0.022f * hash(k, 4)) * (0.5f + 0.5f * sm(0f, 0.25f, q))
                val a = sm(0f, 0.12f, q) * (1f - sm(0.75f, 1f, q)) * amt
                // the wet trail behind a sliding drop
                stroke(p, fade(water, a * 0.45f), r * 0.6f); c.drawLine(x, y - r * 2f - q * e * 0.09f, x, y - r, p)
                path.reset()
                path.moveTo(x, y - r * 2.1f)
                path.cubicTo(x + r * 0.3f, y - r * 1.2f, x + r, y - r * 0.6f, x + r, y)
                path.arcTo(RectF(x - r, y - r, x + r, y + r), 0f, 180f)
                path.cubicTo(x - r, y - r * 0.6f, x - r * 0.3f, y - r * 1.2f, x, y - r * 2.1f)
                path.close()
                fill(p, fade(water, a)); c.drawPath(path, p)
                stroke(p, fade(0xFF2470B8.toInt(), a), max(1f, e * 0.009f)); c.drawPath(path, p)
                fill(p, fade(-1, a)); c.drawCircle(x - r * 0.35f, y - r * 0.15f, r * 0.3f, p)
            }
            // tremble marks on both sides
            stroke(p, fade(0xFF2A2A34.toInt(), amt), max(1f, e * 0.014f))
            for (sd in 0 until 2) {
                val side = if (sd == 0) -1f else 1f
                for (k in 0 until 2) {
                    val x = b.centerX() + side * (b.width() * 0.54f + e * 0.055f * k) + shake * 1.5f
                    val hh = e * (0.11f - 0.03f * k)
                    val oval = RectF(x - e * 0.035f, b.centerY() - hh, x + e * 0.035f, b.centerY() + hh)
                    c.drawArc(oval, if (sd == 0) 130f else -50f, 100f, false, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Sweat", 0xFFAEE4FF)), blend = ModBlend.OVER, clip = false,
    )

    fx(
        ModType.HEARTBREAK_CRACK, "Heartbroken crack", R,
        "A crack runs through a heart over the element.",
        listOf(amount(def = 0.9f), size("Heart size", 0.5f), speed("Breaks / loop", 1, 4, 1)),
        draw { c, p ->
            if (amt <= 0f) return@draw false
            val q = fr(n * t)
            val x = cx; val y = cy
            val s = rad * (0.4f + 0.45f * p("size")) * (if (q < 0.15f) easeOutBack(q / 0.15f) else 1f)
            if (s < 0.5f) return@draw true
            val a = sm(0f, 0.08f, q) * (1f - sm(0.84f, 1f, q)) * amt
            val crack = sm(0.14f, 0.45f, q)
            val split = sm(0.5f, 0.68f, q)
            val drop = sm(0.78f, 1f, q)
            val heart = Path(); heart(heart, x, y, s)
            val zx = floatArrayOf(0f, -0.2f, 0.16f, -0.18f, 0.14f, -0.08f, 0f)
            val zy = floatArrayOf(-0.62f, -0.3f, -0.08f, 0.2f, 0.45f, 0.68f, 1.05f)
            val red = col("color")
            for (sd in 0 until 2) {
                val side = if (sd == 0) -1f else 1f
                val half = Path()
                half.moveTo(x + side * s * 2f, y - s * 2f)
                half.lineTo(x + zx[0] * s, y - s * 2f)
                for (k in zx.indices) half.lineTo(x + zx[k] * s, y + zy[k] * s)
                half.lineTo(x, y + s * 2f); half.lineTo(x + side * s * 2f, y + s * 2f); half.close()
                c.save()
                c.translate(side * split * s * 0.14f, drop * s * 0.5f)
                c.rotate(side * (split * 14f + drop * 14f), x, y + s * 0.9f)
                c.clipPath(half)
                fill(p, fade(red, a * 0.88f)); c.drawPath(heart, p)
                fill(p, fade(0x70FFFFFF, a)); c.drawOval(x - s * 0.75f, y - s * 0.55f, x - s * 0.35f, y - s * 0.2f, p)
                stroke(p, fade(0xFF5A0A1E.toInt(), a), max(1f, s * 0.09f)); c.drawPath(heart, p)
                val line = Path(); line.moveTo(x + zx[0] * s, y + zy[0] * s)
                val upto = crack * (zx.size - 1)
                for (k in 1 until zx.size) {
                    val f = cl(upto - (k - 1))
                    if (f <= 0f) break
                    line.lineTo(x + lerp(zx[k - 1], zx[k], f) * s, y + lerp(zy[k - 1], zy[k], f) * s)
                }
                if (crack > 0f) {
                    stroke(p, fade(-1, a), max(2f, s * 0.14f)); c.drawPath(line, p)
                    stroke(p, fade(0xFF2A0008.toInt(), a), max(1f, s * 0.065f)); c.drawPath(line, p)
                }
                c.restore()
            }
            // shards as it snaps
            val burst = cl((q - 0.5f) / 0.3f)
            if (burst > 0f && burst < 1f) {
                val path = Path()
                for (k in 0 until 6) {
                    val an = TAU * (k / 6f + 0.08f)
                    val d = s * (0.3f + 1.1f * burst)
                    val px = x + cos(an) * d; val py = y + sin(an) * d + burst * burst * s * 0.5f
                    star(path, px, py, s * 0.13f * (1f - burst * 0.5f), 3, 0.5f, k + burst * 5f)
                    fill(p, fade(red, (1f - burst) * amt)); c.drawPath(path, p)
                }
            }
            true
        },
        colors = listOf(col("color", "Heart", 0xFFFF3355)), blend = ModBlend.OVER, clip = false,
    )

    fx(
        ModType.LOVESTRUCK_BOUNCE, "Lovestruck bounce", R,
        "Hearts rise as the element bounces.",
        listOf(amount(def = 0.85f), speed("Bounce pairs / loop", 1, 4, 1), seed()),
        pass {
            if (amt <= 0f) return@pass null
            val v = b10Love(); val cc = col("color")
            val foot = bounds.bottom; val mid = bounds.centerX()
            PassFn { src, dst ->
                for (y in 0 until h) for (x in 0 until w) {
                    val px = x + 0.5f; val py = y + 0.5f
                    val s = sample(src, mid + (px - mid) / (1f + v[1]), foot - (foot - (py + v[0])) / (1f - v[1]))
                    val al = A(s) / 255f
                    var r = rf(s) * al; var g = gf(s) * al; var b = bf(s) * al; var a = al
                    for (k in 0 until 7) {
                        val hs = v[6 + k * 4]; val op = v[7 + k * 4]
                        if (op <= 0f || hs <= 0f) continue
                        val hx = (px - v[4 + k * 4]) / hs; val hy = (v[5 + k * 4] - py) / hs
                        if (abs(hx) > 0.9f || hy < -0.3f || hy > 1.4f) continue
                        val d = b10Heart(hx, hy) * hs
                        val line = max(1f, hs * 0.09f)
                        val cov = cl(0.5f - d + line) * op
                        if (cov <= 0f) continue
                        val inner = cl(0.5f - d)
                        val gx = hx + 0.28f; val gy = hy - 0.8f
                        val glint = if (gx * gx + gy * gy < 0.014f) 0.7f else 0f
                        r = r * (1f - cov) + lerp(1f, lerp(rf(cc), 1f, glint), inner) * cov
                        g = g * (1f - cov) + lerp(1f, lerp(gf(cc), 1f, glint), inner) * cov
                        b = b * (1f - cov) + lerp(1f, lerp(bf(cc), 1f, glint), inner) * cov
                        a = a + cov * (1f - a)
                    }
                    dst[y * w + x] = b10Out(r, g, b, a)
                }
            }
        },
        colors = listOf(col("color", "Hearts", 0xFFFF3D77)), clip = false,
    )
}
