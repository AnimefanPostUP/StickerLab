package com.subspace.stickerlab.anim

import android.graphics.Matrix
import android.graphics.Path
import android.graphics.Rect
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/*
 * The last ideas of docs/effect-ideas that move the element itself, as two effects with a choice
 * of kinds (their variants): BODY_GAG (one pose per frame, [gagPose], shared with its GPU port in
 * [GpuWarpsGags]) and SPLIT_GAG (the element drawn in parts or copies).
 */

/** (Stored by index: new ones only at the end.) */
val BODY_GAGS = arrayOf(
    "Hiccup", "Sneeze", "Yawn stretch", "Shivering", "Mocking wobble", "Shocked zoom", "Exit swerve", "Wide mode", "Skinny mode",
    "Dramatic zoom", "Jumpscare", "Sitting in the corner", "Slightly wrong", "Two states", "Sigh & droop", "Deep zoom crunch", "Blurry cryptid",
    "Cursed smile", "Photoshop fail",
)

/** This only shows for some kinds of an effect. */
internal fun ParamSpec.forKinds(vararg kinds: Int): ParamSpec = copy(visible = { k -> Math.round(k("kind")) in kinds })

private fun rad(deg: Float) = Math.toRadians(deg.toDouble()).toFloat()

/**
 * 0..5 the inverse pose ([rx1Pose]), 6 light, 7 the size of the picture's big pixels (0 = none),
 * 8..11 a local bend: center, size and strength (above 0 a smile, below 0 a pinched waist, 0 none).
 */
fun Gx.gagPose(): FloatArray {
    val v = FloatArray(12); val q = fr(n * t); val a = amt; val foot = rx1Foot()
    val hh = rx1Bh(); val way = if (p("reverse") > 0.5f) -1f else 1f
    var px = foot.x; var py = foot.y; var sx = 1f; var sy = 1f; var rot = 0f; var lean = 0f; var dx = 0f; var dy = 0f; var light = 0f; var pix = 0f
    /** Shaking that closes over the loop: whole swings. */
    fun shake(k: Int, ph: Float = 0f) = sin(TAU * (k * n * t + ph))
    when (i("kind")) {
        0 -> {
            // two quick jolts, the second smaller
            val k = rx1Bump(q, 0.12f, 0.1f) + 0.6f * rx1Bump(q, 0.42f, 0.08f)
            dy = -a * 0.22f * hh * k; sy = 1f + a * 0.22f * k; sx = 1f - a * 0.12f * k; rot = way * a * 0.12f * rx1Bump(q, 0.42f, 0.1f)
        }
        1 -> {
            val wind = sm(0f, 0.42f, q) * (1f - sm(0.44f, 0.5f, q)); val hit = sm(0.45f, 0.51f, q) * (1f - sm(0.56f, 0.85f, q))
            lean = way * a * (-0.3f * wind + 0.6f * hit); sy = 1f + a * (0.16f * wind - 0.28f * hit); sx = 1f + a * (0.2f * hit - 0.06f * wind)
            dx = way * a * 0.02f * u * wind * shake(14); light = 0.1f * a * hit
        }
        2 -> {
            val k = sm(0.05f, 0.45f, q) * (1f - sm(0.68f, 0.92f, q)); sy = 1f + a * 0.32f * k; sx = 1f - a * 0.14f * k
            lean = way * a * 0.12f * k; rot = a * 0.02f * k * shake(9)
            val s = rx1Bump(q, 0.93f, 0.06f); sy -= a * 0.1f * s; sx += a * 0.08f * s
        }
        3 -> { val k = 0.6f + 0.4f * cos(TAU * n * t); dx = a * 0.022f * u * shake(13) * k; dy = a * 0.008f * u * shake(17, 0.2f) * k; sy = 1f - a * 0.05f; sx = 1f + a * 0.02f * shake(11) }
        4 -> {
            py = cy; px = cx; val s = step(6 * n); val side = if (s % 2 == 0) 1f else -1f
            rot = side * way * a * 0.28f; dx = side * a * 0.03f * u; dy = (hash(s % (6 * n), 3) - 0.5f) * a * 0.09f * u; val k = 1f + (hash(s, 5) - 0.5f) * 0.2f * a; sx = k; sy = k
        }
        5 -> {
            // nothing… then a slow, held zoom on the face
            px = cx; py = cy; val k = sm(0.3f, 0.36f, q) * 0.35f + sm(0.36f, 0.86f, q) * 0.65f
            val back = 1f - sm(0.94f, 1f, q); val s = 1f + a * 1.1f * k * back; sx = s; sy = s; light = -0.08f * a * k * back
        }
        6 -> {
            // drifts out of the lane, sliding, and is back from the other side
            val k = sm(0.2f, 0.55f, q); val r = 1f - sm(0.62f, 0.95f, q); val out = k * r
            dx = way * a * 1.5f * rad * out * out; rot = way * a * (0.85f * rx1Bump(q, 0.42f, 0.25f) - 0.4f * rx1Bump(q, 0.78f, 0.17f)); lean = -way * a * 0.35f * rx1Bump(q, 0.35f, 0.2f)
            dy = a * 0.01f * u * shake(12) * out
        }
        7 -> { val k = easeOutBack(sm(0.1f, 0.4f, q)) * (1f - sm(0.7f, 0.9f, q)); px = cx; sx = 1f + a * 1.4f * k; sy = 1f - a * 0.3f * k }
        8 -> { val k = easeOutBack(sm(0.1f, 0.4f, q)) * (1f - sm(0.7f, 0.9f, q)); px = cx; sx = 1f - a * 0.62f * k; sy = 1f + a * 0.3f * k }
        9 -> {
            // cut in, cut in closer, hold with the beat, cut back
            px = cx; py = cy - 0.12f * hh; val lev = if (q < 0.2f) 0f else if (q < 0.4f) 0.35f else if (q < 0.6f) 0.7f else if (q < 0.92f) 1f else 0f
            val since = if (lev == 0f) 1f else fr((q - 0.2f) / 0.2f); val s = 1f + a * (1.5f * lev + 0.12f * exp(-6f * since) * (if (lev > 0f) 1f else 0f)); sx = s; sy = s; light = 0.12f * a * exp(-8f * since) * (if (lev > 0f) 1f else 0f)
        }
        10 -> {
            px = cx; py = cy; val k = sm(0.5f, 0.54f, q) * (1f - sm(0.8f, 0.97f, q)); val s = 1f - a * 0.12f * sm(0.05f, 0.45f, q) * (1f - sm(0.5f, 0.54f, q)) + a * 1.9f * k
            sx = s; sy = s; dx = a * 0.05f * u * k * shake(15); dy = a * 0.05f * u * k * shake(19, 0.3f); light = a * (rx1Bump(q, 0.55f, 0.05f) * 0.9f)
        }
        11 -> { val s = 1f - 0.62f * a; sx = s; sy = s; dx = -way * a * 0.42f * rx1Bw(); rot = way * a * 0.05f * sin(TAU * n * t); sy *= 1f + 0.02f * sin(2f * TAU * n * t) }
        12 -> {
            // one small thing differs after every blink
            px = cx; py = cy; val s = step(4 * n); sx = 1f + (hash(s, 1) - 0.5f) * 0.12f * a; sy = 1f + (hash(s, 2) - 0.5f) * 0.12f * a
            lean = (hash(s, 3) - 0.5f) * 0.16f * a; if (hash(s, 4) > 0.65f) sx = -sx; light = (hash(s, 6) - 0.5f) * 0.12f * a
        }
        13 -> { px = cx; val on = q >= 0.5f; if (on) { sx = -(1f - 0.12f * a); sy = 1f + 0.14f * a; rot = way * 0.12f * a; dy = -0.05f * a * hh }; light = if (on) 0.12f * a else 0f }
        14 -> { val k = sm(0.15f, 0.45f, q) * (1f - sm(0.75f, 0.98f, q)); val br = rx1Bump(q, 0.1f, 0.1f); sy = 1f - a * (0.24f * k - 0.08f * br); sx = 1f + a * 0.12f * k; lean = way * a * 0.18f * k }
        15 -> { px = cx; py = cy; val s = 1f + a * 2.2f * q * q * (1f - sm(0.95f, 1f, q)); sx = s; sy = s; pix = a * 0.09f * u * q * q * (1f - sm(0.95f, 1f, q)); dx = a * 0.03f * u * q * shake(12) * (1f - sm(0.95f, 1f, q)) }
        16 -> { px = cx; py = cy; val s = 1f + 0.12f * a; sx = s; sy = s; dx = a * 0.05f * u * (shake(2) + 0.5f * shake(5, 0.3f)); dy = a * 0.04f * u * (shake(3, 0.1f) + 0.4f * shake(7)); rot = 0.06f * a * shake(1, 0.2f); pix = a * 0.045f * u; light = -0.1f * a }
    }
    when (i("kind")) {
        17 -> { val a0 = anchorAt(0.5f, 0.62f); val k = sm(0.1f, 0.75f, q) * (1f - sm(0.88f, 0.98f, q)); v[8] = a0.x; v[9] = a0.y; v[10] = 0.55f * rad; v[11] = max(0f, a * (0.25f + 0.75f * k)); dx = a * 0.004f * u * shake(15) * k }
        18 -> { v[8] = cx; v[9] = cy + 0.1f * hh; v[10] = 0.45f * hh; v[11] = -a * (0.6f + 0.4f * cos(TAU * n * t)) }
    }
    rx1Pose(v, px, py, sx, sy, rot, lean, dx, dy)
    v[6] = light; v[7] = if (pix < 1.5f) 0f else pix * (0.4f + 1.2f * p("pixels"))
    return v
}

private const val SPLITS_TRIPLE = 0
private const val SPLITS_YELL = 1
private const val SPLITS_WASH = 2

internal fun GenReg.gagsMoveFx() {
    fx(
        EffectType.BODY_GAG, "Body gag", EffectGroup.REACTION,
        "The element acts something out: a hiccup, a sneeze, a yawn, a jumpscare, wide mode and more.",
        listOf(ch("kind", "Act", 0, *BODY_GAGS), amount(def = 0.6f), speed("Times / loop", 1, 6, 1), f("pixels", "Big pixels", 0f, 1f, 0.5f, TrackHint.WIDTH).forKinds(15, 16), b("reverse", "Other side", false), seed().forKinds(4, 12)),
        warp {
            val v = gagPose(); val a = v[0]; val b = v[1]; val cc = v[2]; val d = v[3]; val e = v[4]; val f = v[5]; val l = v[6]; val z = v[7]; val bx = v[8]; val by = v[9]; val br = v[10]; val bk = v[11]
            WarpFn { x0, y0, o ->
                var x = a * x0 + b * y0 + e; var y = cc * x0 + d * y0 + f
                if (z > 0f) { x = (floor(x / z) + 0.5f) * z; y = (floor(y / z) + 0.5f) * z }
                if (bk != 0f) {
                    val ex = (x - bx) / br; val ey = (y - by) / br
                    if (bk > 0f) {
                        // the corners of the mouth pulled out and up
                        val w = exp(-(ex * ex * 0.9f + ey * ey * 3.2f) * 1.4f) * bk
                        x = bx + ex * br / (1f + 0.9f * w); y += w * br * (1.5f * ex * ex - 0.18f)
                    } else {
                        // a waist far too slim, and the straight lines around it bent with it
                        val w = -bk * exp(-ey * ey * 4f)
                        x = bx + ex * br * (1f + 0.9f * w * exp(-ex * ex * 0.35f)); y -= bk * br * 0.1f * sin(ex * 6f) * exp(-ey * ey * 2f)
                    }
                }
                o[0] = x; o[1] = y; o[3] = l
            }
        },
        anchor = "Pivot", clip = false,
    )
    fx(
        EffectType.SPLIT_GAG, "Split gag", EffectGroup.MEME,
        "The element in parts: three copies in a shell game, two halves yelling at each other, or tumbling in a washing machine.",
        listOf(ch("kind", "Gag", 0, "Shell game", "Yelling halves", "Spin cycle"), amount(def = 0.6f), speed("Times / loop", 1, 6, 1), size("Size", 0.5f), b("reverse", "Other way", false)),
        draw { c, p ->
            val way = if (this.p("reverse") > 0.5f) -1f else 1f; val q = fr(n * t); val bw = rx1Bw(); val bh = rx1Bh(); val r = max(bw, bh) / 2f
            val m = Matrix(); val mx = bounds.centerX(); val my = bounds.centerY()
            p.reset(); p.isAntiAlias = true; p.isFilterBitmap = true
            when (i("kind")) {
                SPLITS_TRIPLE -> {
                    // three swaps, and everyone is home again: left-middle, middle-right, left-right would not be: so forth and back
                    val s = 0.34f + 0.3f * this.p("size"); val gap = bw * (0.25f + 0.45f * s) * 1.25f
                    val slots = arrayOf(intArrayOf(0, 1, 2), intArrayOf(1, 0, 2), intArrayOf(2, 0, 1), intArrayOf(2, 1, 0), intArrayOf(1, 2, 0), intArrayOf(0, 2, 1), intArrayOf(0, 1, 2))
                    val k = q * 6f; val j = k.toInt().coerceIn(0, 5); val f = sm(0.05f, 0.95f, k - j)
                    for (back in 0..1) for (e in 0..2) {
                        val a = slots[j][e]; val b = slots[j + 1][e]; val move = (b - a) * way
                        if ((move < 0f) != (back == 0)) continue
                        val arc = sin(PIF * f) * (if (a == b) 0f else if (move > 0f) 1f else -1f); val z = s * (1f + 0.22f * amt * arc)
                        m.reset(); m.setTranslate(-mx, -my); m.postScale(z, z); m.postTranslate(mx + (lerp(a.toFloat(), b.toFloat(), f) - 1f) * gap * way, my + arc * amt * bh * 0.28f)
                        ctx.layer.draw(c, m, p)
                    }
                }
                SPLITS_YELL -> for (k in 0..1) {
                    // each half shakes while it shouts, the other leans away
                    val side = if (k == 0) -1f else 1f; val loud = sm(0f, 0.08f, fr(q + k * 0.5f)) * (1f - sm(0.42f, 0.5f, fr(q + k * 0.5f))); val calm = sm(0f, 0.08f, fr(q + 0.5f + k * 0.5f)) * (1f - sm(0.42f, 0.5f, fr(q + 0.5f + k * 0.5f)))
                    val gap = r * (0.06f + 0.24f * this.p("size")); val x = side * gap / 2 + amt * r * (0.05f * sin(TAU * 16 * n * t) * loud - side * 0.1f * loud + side * 0.14f * calm)
                    c.save(); c.translate(x, amt * r * 0.04f * sin(TAU * 21 * n * t) * loud)
                    c.rotate(amt * side * (6f * calm - 5f * loud), mx, bounds.bottom)
                    if (k == 0) c.clipRect(mx - 4f * r, my - 4f * r, mx, my + 4f * r) else c.clipRect(mx, my - 4f * r, mx + 4f * r, my + 4f * r)
                    ctx.layer.draw(c, 0f, 0f, p); c.restore()
                    // the shouting: lines from the gap toward the other
                    if (loud > 0f) for (j in -2..2) {
                        val an = j * 0.38f; val x0 = mx + side * gap * 0.1f; val y0 = my - bh * 0.15f; val l = r * (0.12f + 0.12f * loud); val d0 = gap * 0.25f + r * 0.05f * abs(sin(TAU * 4 * n * t))
                        stroke(p, 0xFF1A1A1A.toInt(), r * 0.045f); c.drawLine(x0 - side * cos(an) * d0, y0 + sin(an) * (d0 + r * 0.08f), x0 - side * cos(an) * (d0 + l), y0 + sin(an) * (d0 + l + r * 0.08f), p)
                        stroke(p, 0xFFFFE14D.toInt(), r * 0.022f); c.drawLine(x0 - side * cos(an) * d0, y0 + sin(an) * (d0 + r * 0.08f), x0 - side * cos(an) * (d0 + l), y0 + sin(an) * (d0 + l + r * 0.08f), p)
                    }
                }
                SPLITS_WASH -> {
                    val rr = r * (0.75f + 0.4f * this.p("size")); val circle = Path().apply { addCircle(mx, my, rr * 0.84f, Path.Direction.CW) }
                    fill(p, 0xFF9FD8F5.toInt()); c.drawCircle(mx, my, rr * 0.84f, p)
                    c.save(); c.clipPath(circle)
                    val th = TAU * n * t * way; val z = 0.72f; val fall = rr * 0.16f * amt
                    p.reset(); p.isAntiAlias = true; p.isFilterBitmap = true
                    m.setTranslate(-mx, -my); m.postScale(z, z); m.postRotate(360f * n * t * way); m.postTranslate(mx + fall * cos(th), my + fall * sin(2f * th) * 0.6f + rr * 0.1f); ctx.layer.draw(c, m, p)
                    // water sloshing up the side, suds on it
                    val path = Path(); path.moveTo(mx - rr, my + rr)
                    for (j in 0..24) { val x = mx - rr + 2f * rr * j / 24f; path.lineTo(x, my + rr * (0.42f - 0.16f * amt * sin(th + j / 24f * PIF) - 0.04f * sin(TAU * (j / 8f + 2 * n * t)))) }
                    path.lineTo(mx + rr, my + rr); path.close(); fill(p, 0x885FB8EE.toInt()); c.drawPath(path, p)
                    for (j in 0 until 16) { val an = th + TAU * j / 16f; val d = rr * (0.45f + 0.35f * hash(j, 1)); val br = rr * (0.03f + 0.07f * hash(j, 2)); fill(p, 0xAAFFFFFF.toInt()); c.drawCircle(mx + d * cos(an), my + d * sin(an), br, p); stroke(p, 0x66FFFFFF, max(1f, br * 0.2f)); c.drawCircle(mx + d * cos(an), my + d * sin(an), br * 1.2f, p) }
                    c.restore()
                    stroke(p, 0xFFB9C2CC.toInt(), rr * 0.17f); c.drawCircle(mx, my, rr * 0.92f, p); stroke(p, 0xFFEFF3F7.toInt(), rr * 0.05f); c.drawCircle(mx, my, rr * 0.97f, p); stroke(p, 0xFF6E7883.toInt(), rr * 0.025f); c.drawCircle(mx, my, rr * 0.835f, p)
                    stroke(p, 0x88FFFFFF.toInt(), rr * 0.05f); c.drawArc(mx - rr * 0.68f, my - rr * 0.68f, mx + rr * 0.68f, my + rr * 0.68f, 200f, 50f, false, p)
                }
            }
            true
        },
        clip = false,
    )
}
