package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/* Rims, halos and frames of light. See Batch4AFx.kt for the plan / per-pixel structure. */

// ---- rimlit cutout ----------------------------------------------------------------------------------

internal fun Gx.planRimlit(): Plan4 {
    val wd = max(2f, (0.02f + p("size") * 0.09f) * size4)
    val a = rad4(p("angle")) + TAU * fr(sp * t)
    return Plan4(wd * 3f + 3f, wd * 2f + 3f, v4(wd, cos(a), sin(a)), v4(p("around"), p("glow"), p("back")), c1 = col("fill"), c2 = col("rim"), c3 = col("other"))
}

private fun Gx.rimlit(pl: Plan4) = Look4 { e, s, x, y, sd ->
    val wd = pl.a[0]; val d = -sd
    var face = 0f; var face2 = 0f
    if (d < wd * 1.5f && sd < wd * 2.5f) {
        val k = max(1f, wd * 0.5f)
        val gx = e.gx(x, y, k); val gy = e.gy(x, y, k)
        val dot = (gx * pl.a[1] + gy * pl.a[2]) / max(0.001f, hyp4(gx, gy))
        face = sm(-0.25f, 0.85f, dot)
        if (pl.b[2] > 0f) face2 = sm(-0.25f, 0.85f, -dot) * pl.b[2]
    }
    if (sd <= 0.5f) {
        var body = mixRgb(s, pl.c1, amt)
        if (face2 > 0f) body = mixRgb(body, pl.c3, sm(wd * 1.35f, wd * 0.35f, d) * face2)
        mixRgb(body, pl.c2, sm(wd * 1.35f, wd * 0.35f, d) * (pl.b[0] + (0.85f + (0.15f - pl.b[0])) * face))
    } else {
        val base = if (face2 > 0f) overPx(s, k4(pl.c3, exp(-sd / (wd * 0.7f)) * face2 * pl.b[1] * win4(pl, sd))) else s
        overPx(base, k4(pl.c2, exp(-sd / (wd * 0.7f)) * face * pl.b[1] * win4(pl, sd)))
    }
}

// ---- coin rim ---------------------------------------------------------------------------------------

internal fun Gx.planCoin(): Plan4 {
    val wd = max(4f, (0.06f + p("size") * 0.12f) * size4)
    val a = -2.2f + TAU * fr(sp * t)
    return Plan4(3f, wd * 1.5f + 4f, v4(wd, i("count").toFloat(), cos(a), sin(a)), v4(p("face"), p("ridge"), p("notch")), c1 = col("metal"))
}

private fun Gx.coin(pl: Plan4) = Look4 { e, s, x, y, sd ->
    val wd = pl.a[0]; val d = -sd
    if (A(s) == 0 || d < 0f) s
    else if (d > wd) mixRgb(s, pl.c1, pl.b[0] * amt)
    else {
        val k = max(1f, wd * 0.2f)
        val gx = e.gx(x, y, k); val gy = e.gy(x, y, k)
        val face = (gx * pl.a[2] + gy * pl.a[3]) / max(0.001f, hyp4(gx, gy))
        val q = d / wd
        val tooth = sin(TAU * turns4(x, y) * pl.a[1])
        var v = if (q < 0.25f) face * 0.45f
        else if (q < 0.75f) tooth * pl.b[1] + face * 0.12f
        else -face * 0.4f
        if (abs(q - 0.25f) < 0.05f || abs(q - 0.75f) < 0.05f) v -= 0.25f
        var o = mixRgb(s, add4(pl.c1, v), amt)
        // tiny notches cut into the very edge
        if (q < 0.2f) {
            val arc = abs(fr(turns4(x, y) * pl.a[1]) - 0.5f) * TAU * rr4(x, y) / pl.a[1]
            val cut = cl(max(1f, wd * 0.09f) - arc + 0.5f) * amt * pl.b[2]
            o = fade(mixRgb(o, 0xFF2A1800.toInt(), cut), 1f - 0.6f * cut * (if (q < 0.12f) 1f else 0f))
        }
        o
    }
}

// ---- ink blot halo ----------------------------------------------------------------------------------

internal fun Gx.planBlot(): Plan4 {
    val e = size4
    val r = amt * 0.16f * e + 2f
    val a = TAU * fr(sp * t)
    return Plan4(r * 2.6f + 3f, 3f, v4(r, max(4f, 0.075f * e * p("drop")), p("size"), max(3f, 0.06f * e * p("drop"))), v4(cos(a) * 0.35f, sin(a) * 0.35f, p("lobes"), p("mix")), c1 = col("color"), c2 = col("far"))
}

private fun Gx.blot(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val r = pl.a[0]; val cell = pl.a[1]; val fs = pl.a[3]
    if (sd > r * 2.4f) s else {
        val th = turns4(x, y) * TAU
        val n1 = noise(cos(th) * pl.b[2] + pl.b[0] + 7f, sin(th) * pl.b[2] + pl.b[1] + 7f, 1)
        val n2 = noise(x / fs + pl.b[0], y / fs + pl.b[1], 2)
        val reach = r * (0.15f + 1.9f * n1 * n1) + r * 0.9f * (n2 - 0.5f)
        var a = cl(reach - sd + 0.5f) * (0.86f + 0.14f * sm(reach - fs * 0.6f, reach, sd))
        val v = vor(x + 0.5f, y + 0.5f, cell, 5)
        val id = v[2]
        if (id < pl.a[2] * 0.7f && sd < r * 2.2f) a = max(a, cl((0.12f + 0.28f * fr(id * 13f)) * cell - v[0] * cell + 0.5f))
        overPx(s, k4(if (pl.b[3] > 0f) mix(pl.c1, pl.c2, pl.b[3] * cl(sd / (r * 1.5f))) else pl.c1, a))
    }
}

// ---- laser trace edge -------------------------------------------------------------------------------

internal fun Gx.planLaser(): Plan4 {
    val e = size4
    val wd = max(0.9f, (0.006f + p("size") * 0.022f) * e)
    val off = wd + max(1f, 0.02f * e) * p("away")
    return Plan4(off + wd * 14f + 3f, wd * 8f + 3f, v4(wd, off, fr(sp * t), max(0.04f, p("tail") * 0.4f)), v4(if (sp < 0) -1f else 1f, i("heads").coerceAtLeast(1).toFloat(), p("spark")), c1 = col("color"), c2 = col("cool"))
}

private fun Gx.laser(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val wd = pl.a[0]; val dr = abs(sd - pl.a[1])
    if (dr > wd * 13f) s else {
        val turn = turns4(x, y)
        val heads = pl.b[1]; val seg = 1f / heads
        val lag = fr(fr((pl.a[2] - turn) * pl.b[0]) * heads) / heads
        val heat = exp(-lag / pl.a[3]) * cl((seg - lag) * 40f)
        var cc = mix(pl.c2, pl.c1, sm(0f, 0.45f, heat))
        cc = mix(cc, -1, sm(0.75f, 1f, heat))
        val core = cl(wd - dr + 0.5f) * (0.3f + 0.7f * sqrt(heat))
        val glow = exp(-dr / (wd * 3f)) * heat * amt * 0.85f * win4(pl, sd)
        var out = overPx(k4(cc, max(core, glow)), s)
        val arc = min(lag, seg - lag) * TAU * rr4(x, y)
        val d = hyp4(arc, dr)
        val spark = exp(-d / (wd * 2.6f)) * (0.4f + 0.6f * amt) * pl.b[2]
        if (spark > 0.02f) out = overPx(k4(mix(pl.c1, -1, cl(spark * 1.5f)), cl(spark * 1.7f)), out)
        out
    }
}

// ---- plasma corona ----------------------------------------------------------------------------------

internal fun Gx.planPlasma(): Plan4 {
    val e = size4
    val r = amt * 0.3f * e + 2f
    val a = TAU * fr(sp * t)
    return Plan4(r * 1.3f + 3f, 4f, v4(r, 2.5f + p("size") * 7f, cos(a) * 1.1f, sin(a) * 1.1f), v4(fr(sp * t), max(3f, 0.045f * e * p("grain")), p("swirl"), p("core")), c1 = col("inner"), c2 = col("outer"))
}

private fun Gx.plasma(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val r = pl.a[0]; val f = pl.a[1]; val gr = pl.b[1]
    if (sd > r * 1.2f || sd < -1.5f) s else {
        val q0 = max(0f, sd) / r
        val th = turns4(x, y) * TAU + pl.b[2] * sin(TAU * (q0 * 1.1f - pl.b[0])) * min(1f, q0 * 2f)
        val n1 = noise(cos(th) * f + pl.a[2] + 20f, sin(th) * f + pl.a[3] + 20f, 1)
        val n2 = noise(cos(th) * f * 2.3f - pl.a[3] + 20f, sin(th) * f * 2.3f + pl.a[2] + 20f, 2)
        val reach = r * (0.1f + 0.85f * sm(0.3f, 0.82f, n1) + 0.3f * n2)
        val q = max(0f, sd) / max(1f, reach)
        if (q >= 1f) s else {
            val fil = 0.45f + 1.1f * noise(x / gr + pl.a[2], y / gr + pl.a[3], 3)
            val a = cl((1f - q) * 1.6f * fil)
            var cc = mix(pl.c1, pl.c2, sm(0.15f, 0.75f, q))
            cc = mix(cc, -1, sm(0.25f, 0f, q) * pl.b[3])
            overPx(s, k4(cc, a))
        }
    }
}

// ---- frosted rim ------------------------------------------------------------------------------------

internal fun Gx.planFrost(): Plan4 {
    val e = size4
    val cell = max(3.5f, (0.03f + p("size") * 0.07f) * e)
    val wd = amt * 0.11f * e + 2f
    val grow = 0.3f + 0.7f * pulse(sp)
    return Plan4(wd * 1.6f + cell + 3f, wd * 1.6f + cell + 3f, v4(cell, wd * grow, fr(max(1, abs(sp)) * 2 * t)), v4(i("side").toFloat(), p("sparks")), c1 = col("ice"))
}

private fun Gx.frostRim(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val cell = pl.a[0]; val wd = pl.a[1]
    val side = pl.b[0].toInt()
    if (abs(sd) > wd * 1.6f + 1f || (side == 1 && sd < 0f) || (side == 2 && sd > 0f)) s else {
        val v = vor(x + 0.5f, y + 0.5f, cell, 2)
        val f1 = v[0]; val edge = v[1]; val id = v[2]
        val lim = wd * (0.2f + 1.3f * id) * (if (sd < 0f) 0.8f else 1f)
        val cov = cl((lim - abs(sd)) / 1.5f + 0.5f)
        if (cov <= 0f) s else {
            val facet = fr(id * 17f)
            var cc = mix(pl.c1, -1, max(sm(0.18f, 0f, edge), facet * facet))
            cc = add4(cc, (facet - 0.55f) * 0.25f)
            val a = cov * (0.6f + 0.35f * fr(id * 29f) + (if (edge < 0.12f) 0.15f else 0f))
            var out = overPx(k4(cc, a), s)
            if (id > 0.62f + (0.38f - pl.b[1])) {
                val tw = max(0f, sin(TAU * (pl.a[2] + id * 9f)))
                val spark = tw * tw * tw * cl((0.28f - f1) * cell * 0.7f + 0.3f)
                out = overPx(k4(-1, spark), out)
            }
            out
        }
    }
}

// ---- interference edge ------------------------------------------------------------------------------

internal fun Gx.planFringe(): Plan4 {
    val per = max(5f, (0.045f + p("size") * 0.09f) * size4)
    return Plan4(per * (4f + max(0f, p("bands") - 3.8f)) + 3f, per + 3f, v4(per, per * p("bands"), fr(sp * t)), v4(p("wobble"), p("inside")))
}

private fun Gx.fringe(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val per = pl.a[0]; val reach = pl.a[1]; val ph = pl.a[2]
    if (sd > reach || sd < -per * 0.7f) s else {
        val turn = turns4(x, y)
        val wob = per * 0.3f * sin(TAU * (turn * 5f + ph)) * pl.b[0] + per * 0.18f * sin(TAU * (turn * 3f - ph)) * pl.b[0]
        val v = (sd + wob) / per
        val film = v * 0.62f + 0.18f * sin(TAU * (turn * 2f + ph))
        val cc = rgb(255, 0.55f + 0.45f * cos(TAU * film), 0.55f + 0.45f * cos(TAU * (film - 0.333f)), 0.55f + 0.45f * cos(TAU * (film - 0.667f)))
        val band = sm(0.2f, 0.85f, 0.5f + 0.5f * cos(TAU * (v - ph)))
        if (sd <= 0f) overPx(k4(cc, band * pl.b[1] * amt * sm(-per * 0.7f, 0f, sd) * A(s) / 255f), s)
        else overPx(s, k4(cc, band * sm(reach, reach * 0.35f, sd) * amt))
    }
}

// ---- ribbon halo ------------------------------------------------------------------------------------

internal fun Gx.planRibbon(): Plan4 {
    val e = size4
    val wd = max(2f, (0.025f + p("size") * 0.08f) * e)
    val off = max(3f, 0.07f * e) * p("away"); val swing = max(2f, 0.095f * e) * p("swing")
    return Plan4(off + swing + wd * 4f + 3f, swing + wd * 2f + 3f, v4(wd, off, swing, i("twists").toFloat()), v4(fr(sp * t), i("ribbons").coerceAtLeast(1).toFloat()), c1 = col("a"), c2 = col("b"))
}

private fun Gx.ribbon(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val wd = pl.a[0]; val tw = pl.a[3]; val ph = pl.b[0]
    if (sd > pl.a[1] + pl.a[2] + wd * 3f) s else {
        val turn = turns4(x, y)
        var back = 0; var front = 0
        val count = pl.b[1].toInt()
        for (j in 0 until count) {
            val q = TAU * (turn * tw - ph + j / pl.b[1])
            val face = cos(q)
            val half = wd * 0.5f * (0.25f + 0.75f * abs(cos(TAU * (turn * tw - ph * 0.5f * 2f) * 0.5f + j * 1.3f)))
            val d = sd - pl.a[1] - pl.a[2] * sin(q)
            val cov = cl(half - abs(d) + 0.5f)
            var cc = if (j % 2 == 0) pl.c1 else pl.c2
            cc = mix(cc, -1, line4(d + half * 0.35f, max(0.5f, half * 0.18f)) * 0.8f)
            cc = add4(cc, (face - 0.6f) * 0.25f)
            val a = max(cov, exp(-max(0f, abs(d) - half) / wd) * 0.35f * win4(pl, sd)) * amt
            if (face > 0f) front = overPx(k4(cc, a), front) else back = overPx(k4(cc, a), back)
        }
        overPx(front, overPx(s, back))
    }
}

// ---- ghost contours ---------------------------------------------------------------------------------

internal fun Gx.planGhost(): Plan4 {
    val e = size4
    val reach = max(8f, (0.1f + p("size") * 0.3f) * e)
    val wd = max(0.7f, 0.01f * e)
    return Plan4(reach + 4f + wd * max(0f, p("thick") - 1f), 3f, v4(reach, i("copies").toFloat(), i("steps").toFloat(), fr(n * t)), v4(wd * p("thick"), p("fade"), p("mix")), c1 = col("color"), c2 = col("far"))
}

private fun Gx.ghost(pl: Plan4) = Look4 { _, s, _, _, sd ->
    val reach = pl.a[0]; val k = pl.a[1].toInt(); val steps = pl.a[2]; val wd = pl.b[0]
    if (sd <= 0f || sd > reach + wd + 1f) s else {
        var a = 0f
        for (j in 0 until k) {
            val q = fr(pl.a[3] + j / pl.a[1])
            val qs = (floor(q * steps) + 1f) / steps
            val fd = 1f - qs * pl.b[1]
            a = max(a, line4(sd - qs * reach, wd * (1.4f - qs * 0.6f)) * fd)
        }
        overPx(s, k4(if (pl.b[2] > 0f) mix(pl.c1, pl.c2, pl.b[2] * cl(sd / reach)) else pl.c1, a * amt))
    }
}

// ---- bulb studs -------------------------------------------------------------------------------------

internal fun Gx.planBulbs(): Plan4 {
    val e = size4
    val rb = max(2f, (0.022f + p("size") * 0.045f) * e)
    val ev = i("every").coerceAtLeast(2); val inset = p("inset")
    val count = max(2, (3.1416f * (e - rb * 3f) / (rb * 3.3f * p("gap")) / ev).roundToInt()) * ev
    val st = floor(fr(t) * ev * abs(sp)) * (if (sp < 0) -1f else 1f)
    return Plan4(3f, rb * (6f + max(0f, inset - 1.55f)) + 3f, v4(rb, count.toFloat(), st), v4(inset, ev.toFloat()), c1 = col("color"), c2 = col("socket"))
}

private fun Gx.bulbs(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val rb = pl.a[0]; val n = pl.a[1].toInt()
    if (A(s) == 0 || sd > 0.5f || -sd > rb * (5f + max(0f, pl.b[0] - 1.55f))) s else {
        val v = turns4(x, y) * n
        val idx = floor(v).toInt().coerceIn(0, n - 1)
        val arc = (fr(v) - 0.5f) * TAU * rr4(x, y) / n
        val dr = sd + rb * pl.b[0]
        val d = hyp4(arc, dr)
        val lit = Math.floorMod(idx - pl.a[2].toInt(), pl.b[1].toInt()) == 0
        var out = mixRgb(s, pl.c2, cl(rb * 1.45f - d + 0.5f))
        if (lit) out = mixRgb(out, pl.c1, exp(-max(0f, d - rb) / rb) * 0.8f * amt)
        val cov = cl(rb - d + 0.5f)
        if (cov > 0f) {
            val bulb = if (lit) mix(pl.c1, -1, sm(rb, 0f, d)) else add4(mix(pl.c1, pl.c2, 0.55f), 0.25f * sm(rb * 0.5f, 0f, hyp4(arc + rb * 0.3f, dr + rb * 0.3f)))
            out = mixRgb(out, bulb, cov)
        }
        out
    }
}

// ---- gilded edge sweep ------------------------------------------------------------------------------

internal fun Gx.planGild(): Plan4 {
    val e = size4
    val wd = max(2.5f, (0.03f + p("size") * 0.09f) * e)
    return Plan4(wd * 2f + 3f, wd * 2f + 3f, v4(wd, fr(sp * t), max(3f, 0.035f * e)), v4(i("glints").coerceAtLeast(1).toFloat(), p("wide"), p("leaf")), c1 = col("gold"))
}

private fun Gx.gild(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val wd = pl.a[0]
    val cov = cl(wd * 0.5f - sd + 0.5f) * cl(sd + wd * 0.5f + 0.5f)
    val turn = turns4(x, y)
    val q = fr(fr(turn - pl.a[1]) * pl.b[0])
    val dd = min(q, 1f - q) / pl.b[0] / pl.b[1]
    val dd2 = abs(q - 0.5f) / pl.b[0] / pl.b[1]
    val hl = exp(-(dd / 0.075f) * (dd / 0.075f)) + 0.45f * exp(-(dd2 / 0.045f) * (dd2 / 0.045f))
    var out = s
    if (cov > 0f) {
        val v = vor(x + 0.5f, y + 0.5f, pl.a[2], 1)
        val bend = sin(3.1416f * cl(sd / wd + 0.5f))
        var shade = -0.35f + 0.45f * bend + (v[2] - 0.5f) * 0.35f * pl.b[2]
        if (v[1] < 0.07f) shade -= 0.12f * pl.b[2]
        var cc = add4(pl.c1, shade)
        cc = mix(cc, -1, cl(hl * (0.4f + 0.6f * bend)) * amt)
        cc = mixRgb(cc, 0xFF3A2400.toInt(), line4(sd + wd * 0.5f - 0.5f, 0.6f) * 0.7f)
        out = overPx(k4(cc, cov), s)
    }
    // the glint that flares past the leaf
    val flare = hl * exp(-abs(sd) / (wd * 0.7f)) * amt * 0.5f * win4(pl, sd)
    overPx(k4(mix(pl.c1, -1, 0.7f), flare), out)
}

// ---- pinstripe aura ---------------------------------------------------------------------------------

internal fun Gx.planPin(): Plan4 {
    val reach = max(10f, (0.1f + p("size") * 0.28f) * size4)
    val per = max(3f, reach / i("lines").coerceAtLeast(1))
    return Plan4(reach + 4f, 3f, v4(reach, per, fr(sp * t) * 2f, max(1f, per * p("thick"))), v4(0.45f + (0.55f - p("fade")), p("wave") * 1.5f), c1 = col("a"), c2 = col("b"))
}

private fun Gx.pin(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val reach = pl.a[0]; val per = pl.a[1]
    if (sd <= 0f || sd > reach) s else {
        val v = sd / per - pl.a[2] + (if (pl.b[1] > 0f) pl.b[1] * sin(TAU * turns4(x, y) * 6f) else 0f)
        val q = (fr(v) - 0.5f) * per
        val cc = if (Math.floorMod(floor(v).toInt(), 2) == 0) pl.c1 else pl.c2
        val a = line4(q, pl.a[3] * 0.5f) * sm(reach, reach * pl.b[0], sd) * cl(sd - 0.5f)
        overPx(s, k4(cc, a * amt))
    }
}

// ---- shard halo -------------------------------------------------------------------------------------

internal fun Gx.planShard(): Plan4 {
    val len = amt * 0.33f * size4 + 2f
    return Plan4(len + 4f, 3f, v4(len, 0.14f + p("size") * 0.4f, i("count").toFloat(), fr(sp * t)), v4(p("lean"), p("even")), c1 = col("a"), c2 = col("b"))
}

private fun Gx.shard(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val mx = pl.a[0]; val n = pl.a[2].toInt()
    if (A(s) == 255 || sd > mx + 2f) s else {
        val turn = turns4(x, y)
        val period = TAU * rr4(x, y) / n
        var out = 0
        for (j in 0..1) {
            val v = turn * n + j * 0.5f + pl.b[0] * sd / period
            val idx = Math.floorMod(floor(v).toInt(), n)
            val f = fr(v) - 0.5f - (hash(idx, j, 9) - 0.5f) * 0.2f
            val len = mx * (0.3f + 0.7f * lerp(hash(idx, j), 1f, pl.b[1])) * (0.86f + 0.14f * sin(TAU * (pl.a[3] + hash(idx, j, 5)))) * (if (j == 0) 1f else 0.62f)
            val q = sd / max(1f, len)
            val half = pl.a[1] * (if (q < 0.22f) 0.6f + q * 1.8f else max(0f, 1f - q) / 0.78f)
            val cov = cl((half - abs(f)) * period + 0.5f) * cl(len - sd + 0.5f)
            if (cov > 0f) {
                var cc = if (f < 0f) mix(pl.c1, -1, 0.35f) else pl.c2
                cc = mix(cc, -1, line4(f * period, 0.5f) * 0.8f)
                val gl = sin(TAU * (pl.a[3] + hash(idx, j, 3)))
                cc = mix(cc, -1, max(0f, 1f - abs(q - 0.5f - 0.45f * gl) * 5f))
                out = overPx(out, k4(cc, cov * (0.95f - 0.45f * cl(q))))
            }
        }
        overPx(s, out)
    }
}

// ---- drip light -------------------------------------------------------------------------------------

internal fun Gx.planDrip(): Plan4 {
    val e = size4
    val cw = max(5f, (0.08f + p("size") * 0.1f) * e)
    return Plan4(0f, 0f, v4(cw, amt * 0.36f * e + 3f, max(1.6f, cw * 0.27f * p("thick")), fr(sp * t)), v4(if (i("way") == 1) -1f else 1f, i("beads").coerceAtLeast(1).toFloat()), c1 = col("color"))
}

private fun Gx.drip(pl: Plan4) = PassFn { src, dst ->
    val cw = pl.a[0]; val len = pl.a[1]; val rb = pl.a[2]
    val look = len + rb; val way = pl.b[0]; val beads = pl.b[1].toInt()
    val st = max(1f, look / 32f)
    for (y in 0 until h) for (x in 0 until w) {
        val i = y * w + x
        val s = src[i]
        dst[i] = s
        if (A(s) == 255) continue
        val rel = x + 0.5f - cx
        val j = floor(rel / cw).toInt()
        val c = (j + 0.5f + (hash(j, 1) - 0.5f) * 0.3f) * cw
        val dx = rel - c
        if (abs(dx) > rb * 2.5f) continue
        // how far below the shape's lower edge, measured down the middle of the column
        val mx = floor(cx + c).toInt()
        var hit = -1f
        for (k in 0..32) {
            val f = k * st
            if (A(at(src, mx, floor(y + 0.5f - f * way).toInt())) >= 128) { hit = f; break }
        }
        if (hit < 0f) continue
        if (hit > 0f) {
            var lo = hit - st
            var hi = hit
            for (k in 0..2) {
                val mid = (lo + hi) * 0.5f
                if (A(at(src, mx, floor(y + 0.5f - mid * way).toInt())) >= 128) hi = mid else lo = mid
            }
            hit = hi
        }
        var out = 0
        // the wet lip the beads come from
        val lip = cl(rb * 0.8f - hyp4(dx * 0.6f, hit) + 0.5f)
        out = overPx(k4(pl.c1, lip), out)
        for (b in 0 until beads) {
            val q = fr(pl.a[3] + hash(j, 2) + b / pl.b[1])
            val at0 = q * len
            val r = rb * (1f - 0.45f * q)
            val fd = sm(1f, 0.65f, q) * sm(0f, 0.08f, q)
            var dy = hit - at0
            if (dy < 0f) dy *= 0.55f
            val d = hyp4(dx, dy)
            val glow = exp(-max(0f, d - r) / (rb * 0.7f)) * 0.55f
            val tail = if (hit < at0) line4(dx, r * 0.25f) * hit / max(1f, at0) * 0.7f else 0f
            out = overPx(k4(pl.c1, max(glow, tail) * fd), out)
            val cov = cl(r - d + 0.5f)
            if (cov > 0f) out = overPx(k4(mix(pl.c1, -1, sm(r, 0f, hyp4(dx + r * 0.3f, dy + r * 0.3f))), cov * fd), out)
        }
        dst[i] = overPx(s, out)
    }
}

// ---- edge spectrograph ------------------------------------------------------------------------------

internal fun Gx.planEqualizer(): Plan4 {
    val e = size4
    val gap = max(1.5f, 0.025f * e) * p("away")
    val high = amt * 0.28f * e + 3f
    val seg0 = max(3f, 0.035f * e); val seg = seg0 * p("seg")
    return Plan4(gap + high + 8f + max(0f, seg - seg0) * 2f, 3f, v4(gap, high, seg, i("count").toFloat()), v4(fr(n * t), 0.2f + p("size") * 0.26f, p("fill"), p("peak")), c1 = col("low"), c2 = col("high"))
}

private fun Gx.equalizer(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val high = pl.a[1]; val seg = pl.a[2]; val n = pl.a[3].toInt(); val ph = pl.b[0]
    val d = sd - pl.a[0]
    if (A(s) == 255 || d < -0.5f || d > high + seg * 2f) s else {
        val v = turns4(x, y) * n
        val idx = floor(v).toInt().coerceIn(0, n - 1)
        val period = TAU * rr4(x, y) / n
        val arc = (fr(v) - 0.5f) * period
        val lv = cl(0.5f + 0.32f * sin(TAU * (ph + hash(idx, 1))) + 0.22f * sin(TAU * (2f * ph + hash(idx, 2))) + 0.14f * sin(TAU * (3f * ph + hash(idx, 3))))
        val bar = seg + (high - seg) * lv
        val wide = cl(period * pl.b[1] - abs(arc) + 0.5f)
        val qs = fr(d / seg) * seg
        val gap = cl(seg * pl.b[2] - qs + 0.5f) * cl(qs + 0.5f)
        var a = 0f
        if (floor(d / seg) * seg < bar) a = wide * gap
        else if (floor(d / seg) == floor(bar / seg) + 1f) a = wide * gap * pl.b[3]
        val cc = mix(pl.c1, pl.c2, cl(floor(d / seg) * seg / high))
        overPx(s, k4(cc, a))
    }
}

// ---- depth fade rim ---------------------------------------------------------------------------------

internal fun Gx.planAtmos(): Plan4 {
    val dp = max(4f, (0.08f + p("size") * 0.24f) * size4)
    val a = TAU * fr(sp * t)
    return Plan4(dp * 1.5f + 3f, dp + 3f, v4(dp, cos(a), sin(a)), v4(p("clear"), 1.3f * p("cloud"), p("outer")), c1 = col("haze"))
}

private fun Gx.atmos(pl: Plan4) = Look4 { _, s, x, y, sd ->
    val dp = pl.a[0]
    if (sd < -dp || sd > dp * 1.4f) s else {
        val nz = noise(x / (dp * pl.b[1]) + pl.a[1], y / (dp * pl.b[1]) + pl.a[2], 1)
        val out = max(0f, sd)
        val haze = k4(pl.c1, exp(-out / (dp * 0.4f)) * sm(dp * 1.4f, dp * 0.8f, out) * (0.3f + 0.8f * nz) * amt * sm(-dp * 0.3f, 0f, sd) * pl.b[2])
        if (sd <= 0.5f) {
            val k = cl((1f - sm(0f, dp, -sd)) * (0.6f + 0.9f * nz))
            overPx(fade(mixRgb(s, pl.c1, k * amt), 1f - sm(0.55f, 1.1f, k) * pl.b[0] * amt), haze)
        } else overPx(s, haze)
    }
}

// ---- registration -----------------------------------------------------------------------------------

/** The bright doorway behind the element: a tall rectangle of light and its spill on the floor. */
private fun Gx.doorway(): FieldFn {
    val e = size4
    val s = p("size")
    val hw = bounds.width() * 0.5f * (0.95f + s * 0.6f) + 0.04f * e
    val top = bounds.centerY() - bounds.height() * (0.6f + s * 0.35f)
    val bottom = bounds.bottom + bounds.height() * 0.03f
    val mx = bounds.centerX(); val my = (top + bottom) / 2f; val hh = (bottom - top) / 2f
    val wd = max(1.8f, 0.026f * e)
    val br = if (sp == 0) 1f else 0.84f + 0.16f * sin(TAU * sp * t)
    val run = fr(sp * t)
    val cc = col("color"); val spill = p("spill"); val glints = i("glints").toFloat()
    val shape = i("shape"); val round = min(hw, hh)
    return FieldFn { x, y ->
        val qx = abs(x - mx) - hw; val qy = abs(y - my) - hh
        val cr = if (shape == 2 || (shape == 1 && y < my)) round else 0f
        val d = hyp4(max(qx + cr, 0f), max(qy + cr, 0f)) + min(max(qx + cr, qy + cr), 0f) - cr
        val line = cl(wd - abs(d) + 0.5f)
        var a: Float
        var white = line * 0.75f
        if (d <= 0f) {
            a = 0.3f + 0.45f * cl(1f - abs(x - mx) / hw) * cl((y - top) / (hh * 2f))
            a = max(a * br, exp(d / (wd * 2.5f)) * br)
        } else a = exp(-d / (0.09f * e)) * 0.8f * br
        // the light on the floor, widening toward the viewer
        val below = y - bottom
        if (below > 0f) {
            val q = below / (bounds.height() * 0.4f)
            if (q < 1f) a = max(a, sm(2f, -2f, abs(x - mx) - hw * (1f + q * 0.8f)) * (1f - q) * spill * br)
        }
        if (sp != 0) {
            val g = fr(turnsOf(y - my, x - mx) * glints - run)
            white = max(white, line * sm(0.25f, 0f, min(g, 1f - g)))
        }
        a = max(a, line)
        k4(mix(cc, -1, white), a * amt)
    }
}

/** A tilted ring around the element: the far half behind it, the near half and a bright bead in front. */
private fun Gx.haloRing(c: Canvas, pt: Paint): Boolean {
    val e = size4
    val rx = e * (0.55f + p("size") * 0.3f)
    val ry = rx * p("flat") * (1f + 0.25f * sin(TAU * sp * t))
    val tilt = p("angle") + 9f * sin(TAU * sp * t)
    val mid = anchorAt(0.5f, 0.5f)
    val lw = max(1.4f, 0.025f * e) * p("thick")
    val cc = col("color"); val beads = i("beads"); val bead = col("bead")
    val box = RectF(mid.x - rx, mid.y - ry, mid.x + rx, mid.y + ry)
    val phase = fr(sp * t) * 360f + 30f

    fun half(front: Boolean) {
        val start = if (front) 0f else 180f
        val dim = if (front) 1f else 0.65f
        c.save(); c.rotate(tilt, mid.x, mid.y)
        stroke(pt, k4(cc, 0.22f * amt * dim), lw * 4.5f); pt.strokeCap = Paint.Cap.BUTT; c.drawArc(box, start, 180f, false, pt)
        stroke(pt, k4(cc, 0.4f * amt * dim), lw * 2.4f); pt.strokeCap = Paint.Cap.BUTT; c.drawArc(box, start, 180f, false, pt)
        stroke(pt, k4(mix(cc, -1, 0.35f), dim), lw * (if (front) 1f else 0.7f)); c.drawArc(box, start, 180f, false, pt)
        // the beads with tails, orbiting
        for (b in 0 until beads) {
            val at = (phase + b * (360f / beads)) % 360f
            for (k in 8 downTo 0) {
                val a = ((at - k * 6f * (if (sp < 0) -1f else 1f)) % 360f + 360f) % 360f
                if ((a < 180f) != front) continue
                val q = 1f - k / 9f
                val px = mid.x + rx * cos(rad4(a)); val py = mid.y + ry * sin(rad4(a))
                if (k == 0) c.drawCircle(px, py, lw * 2.6f * dim, fill(pt, k4(cc, 0.5f * amt)))
                c.drawCircle(px, py, lw * 1.35f * q * dim, fill(pt, k4(bead, q * q)))
            }
        }
        c.restore()
    }
    half(false)
    ctx.layer.draw(c, 0f, 0f, null)
    half(true)
    return true
}

/** The point at [q] (0..1 round the outline, from the top) of the regular [sides]-gon (0 = circle), into [o]. */
private fun polyPoint(sides: Int, r: Float, q: Float, o: FloatArray) {
    val top = -3.1416f / 2f
    if (sides == 0) {
        o[0] = r * 1.08f * cos(top + TAU * q); o[1] = r * 1.08f * sin(top + TAU * q)
        return
    }
    val rr = r * 1.04f / sqrt(cos(3.1416f / sides))
    val v = q * sides
    val k = floor(v)
    val f = v - k
    val a = top + TAU * k / sides; val b = top + TAU * (k + 1f) / sides
    o[0] = rr * (cos(a) + (cos(b) - cos(a)) * f); o[1] = rr * (sin(a) + (sin(b) - sin(a)) * f)
}

/** A frame behind the element whose shape morphs triangle, square, pentagon, hexagon, circle. */
private fun Gx.polyFrame(c: Canvas, pt: Paint): Boolean {
    val e = size4
    val base = e * 0.5f * (1.14f + p("size") * 0.5f)
    val mid = anchorAt(0.5f, 0.5f)
    val cc = col("color")
    val sides = intArrayOf(3, 4, 5, 6, 0)
    val shape = i("shape"); val echo = p("echo")
    val turn = TAU * fr(i("spin") * t)
    val path = Path()
    val ct = cos(turn); val st = sin(turn)
    val pa = FloatArray(2); val pb = FloatArray(2)
    fun outline(phase: Float, scale: Float) {
        val v = fr(phase) * sides.size
        val k = if (shape > 0) shape - 1 else floor(v).toInt().coerceIn(0, sides.size - 1)
        val f = if (shape > 0) 0f else sm(0.3f, 0.9f, v - k)
        path.reset()
        val steps = 240
        for (j in 0 until steps) {
            val q = j / steps.toFloat()
            polyPoint(sides[k], base, q, pa); polyPoint(sides[(k + 1) % sides.size], base, q, pb)
            val px = lerp(pa[0], pb[0], f) * scale; val py = lerp(pa[1], pb[1], f) * scale
            val x = mid.x + px * ct - py * st; val y = mid.y + px * st + py * ct
            if (j == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }
    val lw = max(1.5f, 0.028f * e) * p("thick")
    // a fainter echo lagging behind, then the frame itself
    outline(sp * t - 0.05f, 1.1f)
    c.drawPath(path, stroke(pt, k4(cc, echo * amt), lw * 0.6f))
    outline(sp * t, 1f)
    c.drawPath(path, stroke(pt, k4(cc, 0.22f * amt), lw * 4f))
    c.drawPath(path, stroke(pt, k4(cc, 0.45f * amt), lw * 2.2f))
    c.drawPath(path, stroke(pt, k4(cc, amt), lw))
    c.drawPath(path, stroke(pt, k4(-1, amt * 0.85f), lw * 0.35f))
    return true
}

/** Slat spacing and drift of the blind shadows (shared with the GPU port). */
internal fun Gx.planBlinds(): Plan4 {
    val per = max(5f, (0.07f + p("size") * 0.22f) * size4)
    val a = rad4(p("angle"))
    return Plan4(0f, 0f, v4(per, cos(a), sin(a), fr(sp * t)), v4(0.04f + p("soft") * 0.45f, p("dark"), p("glow"), 0.5f + (0.5f - p("open"))), c1 = col("color"))
}

internal fun GenReg.batch4BFx() {
    val L = EffectGroup.LIGHT
    val PL = TrackHint.PLAIN
    val on: Gx.() -> Boolean = { amt > 0f }

    fx(
        EffectType.RIMLIT_CUTOUT, "Rimlit cutout", L, "A flat cutout lit only along its edge.",
        listOf(amount("Darkness", 0.9f), size("Rim width", 0.4f), ang("angle", "Light from", -45f), speed("Light turns", -4, 4, 1), f("around", "Rim all around", 0f, 1f, 0.15f), f("glow", "Glow outside", 0f, 1f, 0.75f), f("back", "Second light", 0f, 1f, 0f)),
        pass { if (!on()) null else planRimlit().let { edgePass(it, rimlit(it)) } },
        colors = listOf(col("fill", "Flat color", 0xFF151228), col("rim", "Rim light", 0xFFFFC46B), col("other", "Second light", 0xFF4C8DFF)), clip = false,
    )
    fx(
        EffectType.COIN_RIM, "Coin rim", L, "A raised ridged rim with tiny notches.",
        listOf(amount("Relief", 0.9f), size("Rim width", 0.5f), n("count", "Ridges", 16, 90, 40, PL), speed("Glint turns", -4, 4, 1), f("face", "Metal on the picture", 0f, 1f, 0.22f), f("ridge", "Ridge depth", 0f, 0.8f, 0.28f), f("notch", "Notches", 0f, 1f, 1f)),
        pass { if (!on()) null else planCoin().let { edgePass(it, coin(it)) } },
        colors = listOf(col("metal", "Metal", 0xFFD9A93A)),
    )
    fx(
        EffectType.INK_BLOT_HALO, "Ink blot halo", L, "Irregular ink spill around the shape.",
        listOf(amount("Spread", 0.75f), size("Droplets", 0.55f), speed("Wobbles", 0, 4, 1), seed(), f("lobes", "Tongues", 0.5f, 9f, 3.2f), scaleBy("drop", "Droplet size", 0.4f, 2.5f), f("mix", "Fade to second color", 0f, 1f, 0f)),
        pass { if (!on()) null else planBlot().let { edgePass(it, blot(it)) } },
        colors = listOf(col("color", "Ink", 0xFF14123A), col("far", "Outer color", 0xFFE02A6B)), clip = false,
    )
    fx(
        EffectType.DOORWAY_GLOW, "Doorway glow", L, "A bright rectangular portal outline behind the element.",
        listOf(amount(def = 0.95f), size("Doorway size", 0.4f), speed("Pulses / loop", 0, 6, 1), ch("shape", "Doorway", 0, "Square", "Arched", "Round ends"), f("spill", "Light on the floor", 0f, 1f, 0.65f), n("glints", "Running glints", 1, 8, 2, PL).shownWhen { it("speed") > 0f }),
        field(360) { if (!on()) null else doorway() },
        colors = listOf(col("color", "Light", 0xFFFFD27A)), blend = ModBlend.BEHIND, clip = false,
    )
    fx(
        EffectType.HALO_RING_TILTED, "Halo ring tilted", L, "An elliptical ring that orbits at an angle.",
        listOf(amount("Glow", 0.85f), size("Ring size", 0.45f), ang("angle", "Tilt", -20f), f("flat", "Flatness", 0.1f, 0.6f, 0.3f, PL), speed("Orbits", -4, 4, 1), n("beads", "Beads", 0, 8, 2, PL), scaleBy("thick", "Ring thickness", 0.4f, 3f)),
        draw { c, pt -> haloRing(c, pt) },
        colors = listOf(col("color", "Ring", 0xFFFFD85A), col("bead", "Beads", 0xFFFFFFFF)), clip = false, anchor = "Center",
    )
    fx(
        EffectType.POLY_FRAME_MORPH, "Polygon frame morph", L, "A frame that morphs from triangle to hexagon to circle.",
        listOf(amount(def = 1f), size("Frame size", 0.3f), speed("Morph cycles", 1, 4, 1), n("spin", "Spins", -4, 4, 0, PL), ch("shape", "Shape", 0, "Morphing", "Triangle", "Square", "Pentagon", "Hexagon", "Circle"), scaleBy("thick", "Line thickness", 0.4f, 3f), f("echo", "Second frame", 0f, 1f, 0.35f)),
        draw { c, pt -> if (amt <= 0f) false else polyFrame(c, pt) },
        colors = listOf(col("color", "Frame", 0xFF46F0E0)), blend = ModBlend.BEHIND, clip = false, anchor = "Center",
    )
    fx(
        EffectType.LASER_TRACE_EDGE, "Laser trace edge", L, "A bright point races around the outline leaving a cooling trail.",
        listOf(amount("Glow", 0.85f), size("Thickness", 0.4f), f("tail", "Trail length", 0.1f, 1f, 0.6f, TrackHint.WIDTH), speed("Laps / loop", -6, 6, 1), n("heads", "Laser points", 1, 6, 1, PL), scaleBy("spark", "Spark", 0f, 1.6f), scaleBy("away", "Distance", 0f, 6f)),
        pass { planLaser().let { edgePass(it, laser(it)) } },
        colors = listOf(col("color", "Laser", 0xFFFF4630), col("cool", "Cooled trail", 0xFF5A1470)), clip = false,
    )
    fx(
        EffectType.PLASMA_CORONA, "Plasma corona", L, "Restless tongues of plasma lick out from the whole outline.",
        listOf(amount("Reach", 0.75f), size("Tongues", 0.45f), speed("Churns / loop", 1, 6, 2), seed(), f("swirl", "Twist", 0f, 2f, 0.3f), f("core", "White core", 0f, 1f, 0.8f), scaleBy("grain", "Filament size", 0.4f, 4f)),
        pass { if (!on()) null else planPlasma().let { edgePass(it, plasma(it)) } },
        colors = listOf(col("inner", "Hot", 0xFF66E8FF), col("outer", "Cool", 0xFF8A2BFF)), clip = false,
    )
    fx(
        EffectType.FROSTED_RIM, "Frosted rim", L, "A band of sparkling ice crystals grows and melts along the edge.",
        listOf(amount("Growth", 0.8f), size("Crystal size", 0.4f), speed("Grow and melt", 0, 4, 1), seed(), ch("side", "Grows", 0, "Both sides", "Outside only", "Inside only"), f("sparks", "Sparkles", 0f, 1f, 0.38f)),
        pass { if (!on()) null else planFrost().let { edgePass(it, frostRim(it)) } },
        colors = listOf(col("ice", "Ice", 0xFFA8DCFF)), clip = false,
    )
    fx(
        EffectType.INTERFERENCE_EDGE, "Interference edge", L, "Thin-film color fringes ripple along concentric bands outside the shape.",
        listOf(amount(def = 0.9f), size("Band spacing", 0.4f), speed("Ripples / loop", -6, 6, 1), f("bands", "Bands", 1f, 8f, 3.8f), scaleBy("wobble", "Waviness", 0f, 4f), f("inside", "On the element", 0f, 1f, 0.5f)),
        pass { if (!on()) null else planFringe().let { edgePass(it, fringe(it)) } }, clip = false,
    )
    fx(
        EffectType.RIBBON_HALO, "Ribbon halo", L, "Two twisting light ribbons weave around the contour.",
        listOf(amount(def = 1f), size("Ribbon width", 0.45f), n("twists", "Waves", 1, 8, 3, PL), speed("Turns", -4, 4, 1), n("ribbons", "Ribbons", 1, 5, 2, PL), scaleBy("swing", "Wave height", 0f, 2.5f), scaleBy("away", "Distance", 0f, 3f)),
        pass { if (!on()) null else planRibbon().let { edgePass(it, ribbon(it)) } },
        colors = listOf(col("a", "Ribbon 1", 0xFFFF4FA0), col("b", "Ribbon 2", 0xFF45E0FF)), clip = false,
    )
    fx(
        EffectType.GHOST_CONTOURS, "Ghost contours", L, "Thin copies of the outline expand in steps and fade like sonar.",
        listOf(amount(def = 0.95f), size("Reach", 0.55f), n("copies", "Copies", 1, 6, 3, PL), n("steps", "Steps", 3, 12, 7, PL), speed("Pings / loop", 1, 4, 1), scaleBy("thick", "Line thickness", 0.5f, 5f), f("fade", "Fade outward", 0f, 1f, 0.85f), f("mix", "Fade to second color", 0f, 1f, 0f)),
        pass { if (!on()) null else planGhost().let { edgePass(it, ghost(it)) } },
        colors = listOf(col("color", "Lines", 0xFF8CFFC0), col("far", "Outer color", 0xFF5A6BFF)), clip = false,
    )
    fx(
        EffectType.BULB_STUDS, "Bulb studs", L, "Round lamps set into the inner edge that chase each other.",
        listOf(amount("Glow", 0.85f), size("Lamp size", 0.45f), speed("Chases / loop", -8, 8, 3), scaleBy("gap", "Lamp spacing", 0.9f, 3f), n("every", "One lit of", 2, 6, 3, PL), f("inset", "Distance from the edge", 1.2f, 4f, 1.55f, TrackHint.WIDTH)),
        pass { planBulbs().let { edgePass(it, bulbs(it)) } },
        colors = listOf(col("color", "Lamp", 0xFFFFE070), col("socket", "Socket", 0xFF38241C)),
    )
    fx(
        EffectType.GILDED_SWEEP, "Gilded edge sweep", L, "A gold leaf border with a highlight that travels round it.",
        listOf(amount("Shine", 0.95f), size("Border", 0.45f), speed("Sweeps / loop", -4, 4, 1), seed(), n("glints", "Highlights", 1, 6, 1, PL), scaleBy("wide", "Highlight width", 0.3f, 3f), scaleBy("leaf", "Leaf texture", 0f, 3f)),
        pass { planGild().let { edgePass(it, gild(it)) } },
        colors = listOf(col("gold", "Gold", 0xFFD8A834)), clip = false,
    )
    fx(
        EffectType.PINSTRIPE_AURA, "Pinstripe aura", L, "Fine concentric lines in two colors surround the shape.",
        listOf(amount(def = 1f), size("Reach", 0.5f), n("lines", "Lines", 2, 16, 7, PL), speed("Drift", -6, 6, 1), f("thick", "Line thickness", 0.1f, 1f, 0.34f), f("wave", "Waviness", 0f, 1f, 0f), f("fade", "Soft outer end", 0.02f, 1f, 0.55f)),
        pass { if (!on()) null else planPin().let { edgePass(it, pin(it)) } },
        colors = listOf(col("a", "Line 1", 0xFFFF5470), col("b", "Line 2", 0xFFFFF2C8)), clip = false,
    )
    fx(
        EffectType.SHARD_HALO, "Shard halo", L, "Angular crystal spikes of light radiate from the contour.",
        listOf(amount("Length", 0.75f), size("Shard width", 0.55f), n("count", "Shards", 6, 48, 16, PL), speed("Glints / loop", 0, 4, 1), seed(), f("lean", "Lean", -1.5f, 1.5f, 0f), f("even", "Even length", 0f, 1f, 0f)),
        pass { if (!on()) null else planShard().let { edgePass(it, shard(it)) } },
        colors = listOf(col("a", "Bright face", 0xFF9CF4FF), col("b", "Deep face", 0xFF5560FF)), clip = false,
    )
    fx(
        EffectType.DRIP_LIGHT, "Drip light", L, "Glowing liquid beads run down from the lower edge and fade.",
        listOf(amount("Fall length", 0.8f), size("Bead size", 0.45f), speed("Drips / loop", 1, 6, 1), seed(), ch("way", "Runs", 0, "Down", "Up"), n("beads", "Beads per drip", 1, 5, 2, PL), scaleBy("thick", "Bead thickness", 0.5f, 1.7f)),
        pass { if (!on()) null else drip(planDrip()) },
        colors = listOf(col("color", "Liquid", 0xFF7CFF4A)), clip = false,
    )
    fx(
        EffectType.EDGE_EQUALIZER, "Edge spectrograph", L, "Light bars stand out from the outline and bounce like an equalizer.",
        listOf(amount("Height", 0.8f), size("Bar width", 0.55f), n("count", "Bars", 10, 72, 28, PL), speed("Beats / loop", 1, 8, 2), seed(), scaleBy("seg", "Segment height", 0.8f, 5f), f("fill", "Segment fill", 0.3f, 1.2f, 0.72f), f("peak", "Peak marks", 0f, 1f, 0.55f), scaleBy("away", "Distance", 0f, 5f)),
        pass { if (!on()) null else planEqualizer().let { edgePass(it, equalizer(it)) } },
        colors = listOf(col("low", "Low", 0xFF35F59A), col("high", "High", 0xFFFF3D7F)), clip = false,
    )
    fx(
        EffectType.ATMOS_RIM, "Depth fade rim", L, "Edges fade into a tinted haze so the middle stands forward.",
        listOf(amount(def = 0.9f), size("Depth", 0.5f), speed("Haze drifts", 0, 4, 1), f("clear", "See-through edge", 0f, 1f, 0.55f), scaleBy("cloud", "Cloud size", 0.2f, 3f), scaleBy("outer", "Haze outside", 0f, 2f)),
        pass { if (!on()) null else planAtmos().let { edgePass(it, atmos(it)) } },
        colors = listOf(col("haze", "Haze", 0xFF9FC4F0)), clip = false,
    )
    fx(
        EffectType.VENETIAN_LIGHT, "Venetian light", L, "Bands of light and shade from window blinds slide across the element.",
        listOf(amount(def = 0.85f), size("Slat spacing", 0.35f), ang("angle", "Blind angle", -20f), soft(0.3f), speed("Slats per loop", -8, 8, 1), f("open", "Slats open", 0.1f, 0.9f, 0.5f), f("dark", "Shade", 0f, 1f, 0.72f), f("glow", "Sunlight", 0f, 1.5f, 0.45f)),
        recolor {
            if (amt <= 0f) return@recolor null
            val pl = planBlinds()
            val per = pl.a[0]; val ca = pl.a[1]; val sa = pl.a[2]; val ph = pl.a[3]; val so = pl.b[0]; val th = pl.b[3]
            PixFn { c, x, y ->
                val v = ((y + 0.5f - cy) * ca - (x + 0.5f - cx) * sa) / per - ph
                val lit = sm(th - so, th + so, 0.5f + 0.5f * cos(TAU * v))
                val mul = 1f - pl.b[1] * amt * (1f - lit)
                val glow = pl.b[2] * amt * lit
                rgb(A(c), rf(c) * mul + rf(pl.c1) * glow * (0.35f + rf(c)), gf(c) * mul + gf(pl.c1) * glow * (0.35f + gf(c)), bf(c) * mul + bf(pl.c1) * glow * (0.35f + bf(c)))
            }
        },
        colors = listOf(col("color", "Sunlight", 0xFFFFD890)),
    )
}
