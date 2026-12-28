package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The seventh set: 200 more decals (GenFxDecals3..6.kt). This file: the shared shape helpers of the
 * set, then face & eyes, hats & headwear and accessories.
 */

/** A closed polygon through [v] (x, y pairs). */
fun dcPoly(path: Path, vararg v: Float): Path {
    path.reset(); path.moveTo(v[0], v[1])
    var k = 2
    while (k + 1 < v.size) { path.lineTo(v[k], v[k + 1]); k += 2 }
    path.close(); return path
}

/** Fills [path] with [fillC] and outlines it ([w] wide, 0 = no outline) in [ink]. */
fun Gx.dcShape(c: Canvas, p: Paint, path: Path, fillC: Int, w: Float, ink: Int = dcInk(fillC)) {
    fill(p, fillC); c.drawPath(path, p)
    if (w > 0f) { stroke(p, ink, w); c.drawPath(path, p) }
}

/** A shaded ball (light from the top left). */
fun Gx.dcBall(c: Canvas, p: Paint, x: Float, y: Float, r: Float, cc: Int) {
    if (r <= 0.5f) return
    p.reset(); p.isAntiAlias = true
    p.shader = RadialGradient(x - r * 0.35f, y - r * 0.35f, r * 1.4f, intArrayOf(mix(cc, -1, 0.45f), cc, dcInk(cc, 0.35f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
    c.drawCircle(x, y, r, p); p.shader = null
}

/** A spiral of [turns] turns from ([x], [y]) out to [r], turned by [rot] radians. */
fun dcSpiral(path: Path, x: Float, y: Float, r: Float, turns: Float, rot: Float = 0f) {
    path.reset()
    val n = (turns * 24).toInt().coerceAtLeast(4)
    for (k in 0..n) {
        val q = k / n.toFloat(); val a = rot + TAU * turns * q; val rr = r * q
        if (k == 0) path.moveTo(x + cos(a) * rr, y + sin(a) * rr) else path.lineTo(x + cos(a) * rr, y + sin(a) * rr)
    }
}

/** Runs [body] clipped to the oval [r]. */
inline fun dcInOval(c: Canvas, r: RectF, body: () -> Unit) {
    val ov = Path(); ov.addOval(r, Path.Direction.CW)
    c.save(); c.clipPath(ov); body(); c.restore()
}

fun GenReg.decalFx3() {
    faceDecals3(); headDecals3(); wearDecals3()
}

// ---- face & eyes ---------------------------------------------------------------------------------

private fun GenReg.faceDecals3() {
    decal(
        EffectType.ANGRY_BROWS, "Angry brows", "Thick furious eyebrows slanting down over the eyes, twitching.",
        listOf(size("Brow size", 0.4f), gapParam(), speed("Twitches", 0, 8, 2), scl("slant", "Slant", 2.5f, -1f), lineW(), lineSoft()), "Between the eyes", listOf(col("color", "Brows", 0xFF2A1A10)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.07f + p("size") * 0.16f)
        val dy = if (sp == 0) 0f else -s * 0.2f * dcBump(fr(sp * t), 0f, 0.2f)
        stroke(p, col("color"), s * 0.4f)
        // how far each end is above or below the brow's middle
        val rise = 0.35f * p("slant")
        for (side in DC_SIDES) {
            val x = e.x + side * g
            val y0 = if (p("slant") == 1f) e.y - s * 0.55f else e.y - s * (0.9f - rise)
            val y1 = if (p("slant") == 1f) e.y - s * 1.25f else e.y - s * (0.9f + rise)
            c.drawLine(x - side * s * 0.8f, y0 + dy, x + side * s * 0.9f, y1 + dy, p)
        }
        true
    }
    decal(
        EffectType.WORRIED_BROWS, "Worried brows", "Eyebrows tilted up in the middle, nervously wobbling.",
        listOf(size("Brow size", 0.4f), gapParam(), speed("Wobbles", 0, 8, 3), scl("slant", "Slant", 2.5f, -1f), lineW(), lineSoft()), "Between the eyes", listOf(col("color", "Brows", 0xFF2A1A10)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.07f + p("size") * 0.16f); val dy = dcWob(s * 0.1f)
        stroke(p, col("color"), s * 0.3f)
        val path = Path()
        for (side in DC_SIDES) {
            val x = e.x + side * g
            val k = p("slant")
            val y0 = if (k == 1f) e.y - s * 1.35f else e.y - s * (1.1f + 0.25f * k)
            val y1 = if (k == 1f) e.y - s * 0.85f else e.y - s * (1.1f - 0.25f * k)
            path.reset(); path.moveTo(x - side * s * 0.8f, y0 + dy)
            path.quadTo(x, e.y - s * 1.15f + dy, x + side * s * 0.9f, y1 - dy); c.drawPath(path, p)
        }
        true
    }
    decal(
        EffectType.WHISKERS, "Whiskers", "Cat whiskers on both cheeks, twitching.",
        listOf(size("Length", 0.4f), gapParam(0.3f, "Distance"), speed("Twitches", 0, 8, 2), n("count", "Per side", 1, 6, 3, TrackHint.PLAIN), scl("spread", "Spread", 2.5f, 0f), lineW(), lineSoft()), "Nose", listOf(col("color", "Whiskers", 0xFF1A1A1A)), lean = 0.5f to 0.55f,
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.55f); val g = bounds.width() * (0.05f + p("gap") * 0.2f); val s = rad * (0.2f + p("size") * 0.4f)
        stroke(p, col("color"), u * 0.004f)
        for ((ix, side) in DC_SIDES.withIndex()) {
            val x0 = n0.x + side * g
            dcTurned(c, dcWob(6f, sp, ix * 0.5f), x0, n0.y) {
                val nw = i("count"); val sprd = p("spread")
                for (j in 0 until nw) {
                    // from −1 to 1 however many there are
                    val k = if (nw == 1) 0f else (j - (nw - 1) / 2f) * 2f / (nw - 1)
                    c.drawLine(x0, n0.y + k * s * 0.06f, x0 + side * s, n0.y + k * s * 0.22f * sprd - s * 0.05f, p)
                }
            }
        }
        true
    }
    decal(
        EffectType.ANIMAL_NOSE, "Animal nose", "A little pink animal nose with a ω mouth, sniffing.",
        listOf(size("Nose size", 0.4f), speed("Sniffs", 0, 8, 3), b("mouth", "Mouth below", true), lineW(), lineSoft()), "Nose",
        listOf(col("color", "Nose", 0xFFFF8FAB), col("ink", "Mouth", 0xFF2A1A1A)), lean = 0.5f to 0.52f,
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.52f); val s = rad * (0.05f + p("size") * 0.12f); val x = n0.x; val y = n0.y
        val sn = if (sp == 0) 1f else 1f + 0.08f * dcBump(fr(sp * t), 0f, 0.15f)
        stroke(p, col("ink"), s * 0.09f)
        if (i("mouth") == 1) {
            c.drawLine(x, y + s * 0.3f, x, y + s * 0.55f, p)
            c.drawArc(RectF(x - s * 0.5f, y + s * 0.3f, x, y + s * 0.8f), 0f, 180f, false, p)
            c.drawArc(RectF(x, y + s * 0.3f, x + s * 0.5f, y + s * 0.8f), 0f, 180f, false, p)
        }
        dcScaled(c, sn, sn, x, y) {
            val path = Path(); path.moveTo(x - s * 0.5f, y - s * 0.3f); path.quadTo(x, y - s * 0.45f, x + s * 0.5f, y - s * 0.3f)
            path.quadTo(x + s * 0.4f, y + s * 0.1f, x, y + s * 0.3f); path.quadTo(x - s * 0.4f, y + s * 0.1f, x - s * 0.5f, y - s * 0.3f); path.close()
            dcShape(c, p, path, col("color"), s * 0.06f)
            fill(p, 0xAAFFFFFF.toInt()); c.drawOval(x - s * 0.3f, y - s * 0.3f, x - s * 0.05f, y - s * 0.15f, p)
        }
        true
    }
    decal(
        EffectType.SWIRL_CHEEKS, "Swirl cheeks", "Red cartoon swirls on the cheeks, spinning: flustered!",
        listOf(size("Swirl size", 0.4f), gapParam(0.5f, "Cheek distance"), speed("Spins", 0, 4, 1), f("turns", "Windings", 1f, 5f, 2.5f, TrackHint.PLAIN, "%.1f"), lineW(), lineSoft()), "Between the cheeks",
        listOf(col("color", "Swirls", 0xFFFF4D6D)), lean = 0.5f to 0.55f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.55f); val g = dcGap(); val s = rad * (0.05f + p("size") * 0.12f); val path = Path()
        stroke(p, col("color"), s * 0.15f)
        for (side in DC_SIDES) { dcSpiral(path, e.x + side * g, e.y, s, p("turns"), side * TAU * sp * t); c.drawPath(path, p) }
        true
    }
    decal(
        EffectType.ANIME_SHINE, "Anime eye shine", "Big sparkly highlights in the eyes, twinkling.",
        listOf(size("Shine size", 0.4f), gapParam(), speed("Twinkles", 0, 8, 2), eyesParam(), b("star", "Sparkle", true)), "Between the eyes",
        listOf(col("color", "Shine", 0xFFFFFFFF)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.05f + p("size") * 0.12f)
        val tw = if (sp == 0) 1f else 0.8f + 0.2f * pulse(); val st = Path()
        fill(p, col("color"))
        for (side in dcEyes()) {
            val x = e.x + side * g
            c.drawCircle(x + s * 0.25f, e.y - s * 0.25f, s * 0.3f * tw, p); c.drawCircle(x - s * 0.25f, e.y + s * 0.2f, s * 0.14f, p)
            if (i("star") == 1) { star(st, x + s * 0.65f, e.y - s * 0.65f, s * 0.35f * tw, 4, 0.25f); c.drawPath(st, p) }
        }
        true
    }
    decal(
        EffectType.SHIFTY_EYES, "Shifty eyes", "Suspicious half-closed eyes darting left and right.",
        listOf(size("Eye size", 0.4f), gapParam(), speed("Darts", 0, 8, 2), f("drop", "Lids lower", -0.4f, 0.8f, 0f, TrackHint.HEIGHT), lineW(), lineSoft()), "Between the eyes", listOf(col("lid", "Lids", 0xFFE8B48A), col("iris", "Pupils", 0xFF000000)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.07f + p("size") * 0.16f)
        val dx = if (sp == 0) s * 0.45f else s * 0.45f * max(-1f, min(1f, osc(sp) * 2.5f))
        for (side in DC_SIDES) {
            val x = e.x + side * g; val r = RectF(x - s, e.y - s * 0.7f, x + s, e.y + s * 0.7f)
            fill(p, -1); c.drawOval(r, p)
            fill(p, col("iris")); c.drawCircle(x + dx, e.y + s * 0.1f, s * 0.38f, p)
            dcInOval(c, r) {
                fill(p, col("lid")); c.drawRect(r.left, r.top, r.right, e.y - s * 0.2f + s * p("drop"), p)
                stroke(p, DC_BLACK, s * 0.12f); c.drawLine(r.left, e.y - s * 0.2f + s * p("drop"), r.right, e.y - s * 0.2f + s * p("drop"), p)
            }
            stroke(p, DC_BLACK, s * 0.08f); c.drawOval(r, p)
        }
        true
    }
    decal(
        EffectType.SLEEPY_LIDS, "Sleepy eyes", "Heavy eyelids drooping shut and blinking back open.",
        listOf(size("Eye size", 0.4f), gapParam(), speed("Droops", 0, 4, 1), eyesParam(), lineW(), lineSoft()), "Between the eyes", listOf(col("lid", "Lids", 0xFFE8B48A), col("iris", "Pupils", 0xFF000000)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.07f + p("size") * 0.16f)
        val droop = if (sp == 0) 0.55f else 0.45f + 0.4f * pulse()
        for (side in dcEyes()) {
            val x = e.x + side * g; val r = RectF(x - s, e.y - s * 0.7f, x + s, e.y + s * 0.7f)
            fill(p, -1); c.drawOval(r, p)
            fill(p, col("iris")); c.drawCircle(x, e.y + s * 0.15f, s * 0.4f, p)
            val ly = r.top + r.height() * droop
            dcInOval(c, r) {
                fill(p, col("lid")); c.drawRect(r.left, r.top, r.right, ly, p)
                stroke(p, DC_BLACK, s * 0.12f); c.drawLine(r.left, ly, r.right, ly, p)
            }
            stroke(p, DC_BLACK, s * 0.08f); c.drawOval(r, p)
        }
        true
    }
    decal(
        EffectType.EYELASHES, "Eyelashes", "Long curly lashes over the eyes, fluttering.",
        listOf(size("Lash size", 0.4f), gapParam(), speed("Flutters", 0, 8, 3), n("count", "Lashes", 1, 7, 3, TrackHint.PLAIN), scl("len", "Length", 2.5f, 0.3f), lineW(), lineSoft()), "Between the eyes", listOf(col("color", "Lashes", 0xFF141414)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.07f + p("size") * 0.16f)
        val fl = if (sp == 0) 1f else 0.75f + 0.25f * abs(osc(sp)); val path = Path()
        stroke(p, col("color"), s * 0.12f)
        for (side in DC_SIDES) {
            val x = e.x + side * g
            c.drawArc(RectF(x - s, e.y - s * 0.7f, x + s, e.y + s * 0.7f), 200f, 140f, false, p)
            val nl = i("count")
            for (k in 0 until nl) {
                val a = -PIF / 2f + side * (if (nl == 3) 0.35f + k * 0.4f else if (nl == 1) 0.75f else 0.35f + k * 0.8f / (nl - 1))
                val ox = x + cos(a) * s; val oy = e.y + sin(a) * s * 0.7f; val l = s * 0.55f * fl * p("len")
                path.reset(); path.moveTo(ox, oy); path.quadTo(ox + cos(a) * l, oy + sin(a) * l, ox + cos(a + side * 0.6f) * l * 1.2f, oy + sin(a + side * 0.6f) * l * 1.2f)
                c.drawPath(path, p)
            }
        }
        true
    }
    decal(
        EffectType.FACE_GEMS, "Face gems", "Little sparkling gems stuck under the eyes.",
        listOf(size("Gem size", 0.4f), gapParam(), speed("Glints", 0, 4, 1), n("count", "Per side", 1, 6, 3, TrackHint.PLAIN), ch("shape", "Shape", 0, "Gems", "Stars", "Hearts", "Round")), "Under the eyes",
        listOf(col("color", "Gems", 0xFF7FE3FF)), lean = 0.5f to 0.47f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.47f); val g = dcGap(); val s = rad * (0.03f + p("size") * 0.07f); val path = Path(); val st = Path()
        val ng = i("count"); val mid = (ng - 1) / 2f; val shape = i("shape")
        for ((ix, side) in DC_SIDES.withIndex()) for (k in 0 until ng) {
            val gx = e.x + side * g + (k - mid) * s * 1.3f; val gy = e.y + abs(k - mid) * -s * 0.4f + s * 0.4f
            val r = s * (if (k.toFloat() == mid) 0.8f else 0.55f); val cc = fromHsv(fr(hsv(col("color"), FloatArray(3))[0] + k * 0.08f), 0.5f, 1f)
            val gem = if (shape == 0) dcPoly(path, gx, gy - r, gx + r * 0.6f, gy, gx, gy + r, gx - r * 0.6f, gy) else { dcMark(path, shape, gx, gy, r * 0.9f); path }
            dcShape(c, p, gem, cc, r * 0.12f, -1)
            val gl = if (sp == 0) 0f else dcBump(fr(sp * t + ix * 0.3f + k * 0.15f), 0f, 0.2f)
            if (gl > 0f) { fill(p, fade(-1, gl)); star(st, gx + r * 0.3f, gy - r * 0.4f, r * 0.8f * gl, 4, 0.2f); c.drawPath(st, p) }
        }
        true
    }
    decal(
        EffectType.NOSEBLEED, "Nosebleed", "The anime nosebleed: two red streams dripping from the nose.",
        listOf(size("Size", 0.4f), speed("Drips", 1, 4, 1), ch("sides", "Nostrils", 0, "Both", "Left", "Right"), scl("len", "Length"), lineW(), lineSoft()), "Nose", listOf(col("color", "Blood", 0xFFE0102A)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.55f); val s = rad * (0.03f + p("size") * 0.06f); val q = fr(sp * t); val a = 1f - sm(0.9f, 1f, q)
        val path = Path()
        val which = i("sides")
        for (side in DC_SIDES) {
            if (which == 1 && side > 0f || which == 2 && side < 0f) continue
            val x = n0.x + side * s * 0.6f; val len = s * (1f + 2.5f * q) * p("len")
            stroke(p, fade(col("color"), a), s * 0.45f); c.drawLine(x, n0.y, x + side * s * 0.15f, n0.y + len, p)
            dcDrop(path, x + side * s * 0.15f, n0.y + len + s * 0.3f, s * 0.35f); fill(p, fade(col("color"), a)); c.drawPath(path, p)
        }
        true
    }
    decal(
        EffectType.BEARD, "Beard", "A full bushy beard and mustache around the mouth.",
        listOf(size("Beard size", 0.4f), speed("Wiggles", 0, 4, 0), scl("len", "Length", 2f, 0.6f), b("mustache", "Mustache", true)), "Mouth", listOf(col("color", "Beard", 0xFF5A3A22)), lean = 0.5f to 0.72f,
    ) { c, p ->
        val ch = anchorAt(0.5f, 0.72f); val w = bounds.width() * (0.22f + p("size") * 0.18f); val h = w * 0.85f; val x = ch.x; val y = ch.y
        val cc = col("color")
        dcTurned(c, dcWob(3f), x, y - h * 0.4f) {
            val outer = Path(); outer.addOval(RectF(x - w, y - h, x + w, y + h), Path.Direction.CW)
            val cut = Path(); cut.addRect(x - w - 1f, y - h - 1f, x + w + 1f, y - h * 0.45f, Path.Direction.CW)
            val face = Path(); face.addOval(RectF(x - w * 0.72f, y - h * 0.95f, x + w * 0.72f, y + h * 0.3f), Path.Direction.CW)
            outer.op(cut, Path.Op.DIFFERENCE); outer.op(face, Path.Op.DIFFERENCE)
            // a longer beard hangs from where it begins under the cheeks
            c.save(); if (p("len") != 1f) c.scale(1f, p("len"), x, y - h * 0.45f)
            dcShape(c, p, outer, cc, w * 0.02f, dcInk(cc, 0.3f))
            c.restore()
            val mu = Path(); mu.moveTo(x - w * 0.55f, y + h * 0.05f); mu.quadTo(x, y - h * 0.35f, x + w * 0.55f, y + h * 0.05f)
            mu.quadTo(x, y - h * 0.1f, x - w * 0.55f, y + h * 0.05f); mu.close()
            if (i("mustache") == 1) dcShape(c, p, mu, cc, w * 0.02f, dcInk(cc, 0.3f))
        }
        true
    }
    decal(
        EffectType.BUCK_TEETH, "Buck teeth", "Two big goofy front teeth, chattering.",
        listOf(size("Teeth size", 0.4f), speed("Chatters", 0, 12, 4), scl("len", "Length", 2.5f, 0.4f), f("gap", "Tooth gap", 0f, 0.5f, 0.02f, TrackHint.WIDTH), lineW(), lineSoft()), "Mouth",
        listOf(col("color", "Teeth", 0xFFFFFFFF)), lean = 0.5f to 0.7f,
    ) { c, p ->
        val m0 = anchorAt(0.5f, 0.7f); val s = rad * (0.06f + p("size") * 0.14f); val bob = if (sp == 0) 0f else s * 0.08f * abs(osc(sp))
        for (side in DC_SIDES) {
            val half = p("gap")
            val l = if (side < 0f) m0.x - s * (0.4f + half) else m0.x + s * half
            val r = RectF(l, m0.y, l + s * 0.4f, m0.y + s * 0.55f * p("len") + bob)
            fill(p, col("color")); c.drawRoundRect(r, s * 0.08f, s * 0.08f, p)
            stroke(p, 0xFF8A8A92.toInt(), s * 0.05f); c.drawRoundRect(r, s * 0.08f, s * 0.08f, p)
        }
        true
    }
    decal(
        EffectType.SHOCK_MOUTH, "Shocked mouth", "A gaping O mouth stretching in shock.",
        listOf(size("Mouth size", 0.4f), speed("Gasps", 0, 8, 2), scl("width", "Width", 2.2f, 0.5f), b("teeth", "Teeth", false), lineW(), lineSoft()), "Mouth",
        listOf(col("color", "Mouth", 0xFF3A0A12), col("tongue", "Tongue", 0xFFFF6F91)), lean = 0.5f to 0.72f,
    ) { c, p ->
        val m0 = anchorAt(0.5f, 0.72f); val s = rad * (0.08f + p("size") * 0.16f)
        val sy = if (sp == 0) 1f else 0.85f + 0.25f * pulse()
        val wk = p("width")
        val r = RectF(m0.x - s * 0.4f * wk, m0.y - s * 0.55f * sy, m0.x + s * 0.4f * wk, m0.y + s * 0.55f * sy)
        fill(p, col("color")); c.drawOval(r, p)
        dcInOval(c, r) {
            fill(p, col("tongue")); c.drawOval(m0.x - s * 0.35f * wk, r.bottom - s * 0.35f, m0.x + s * 0.35f * wk, r.bottom + s * 0.2f, p)
            if (i("teeth") == 1) { fill(p, -1); c.drawRect(r.left, r.top, r.right, r.top + r.height() * 0.18f, p) }
        }
        stroke(p, dcInk(col("color"), 0.5f), s * 0.07f); c.drawOval(r, p)
        true
    }
    decal(
        EffectType.CAT_MOUTH, "Cat mouth", "A smug little :3 cat mouth.",
        listOf(size("Mouth size", 0.4f), speed("Wiggles", 0, 8, 0), b("fang", "Little fang", false), lineW(), lineSoft()), "Mouth", listOf(col("color", "Ink", 0xFF1A1A1A)), lean = 0.5f to 0.7f,
    ) { c, p ->
        val m0 = anchorAt(0.5f, 0.7f); val s = rad * (0.06f + p("size") * 0.14f)
        if (i("fang") == 1) {
            val path = Path(); dcPoly(path, m0.x + s * 0.1f, m0.y + s * 0.2f, m0.x + s * 0.36f, m0.y + s * 0.2f, m0.x + s * 0.23f, m0.y + s * 0.55f)
            dcShape(c, p, path, -1, s * 0.05f, col("color"))
        }
        dcScaled(c, 1f, if (sp == 0) 1f else 1f + 0.15f * osc(sp), m0.x, m0.y - s * 0.25f) {
            stroke(p, col("color"), s * 0.12f)
            c.drawArc(RectF(m0.x - s * 0.5f, m0.y - s * 0.25f, m0.x, m0.y + s * 0.25f), 0f, 180f, false, p)
            c.drawArc(RectF(m0.x, m0.y - s * 0.25f, m0.x + s * 0.5f, m0.y + s * 0.25f), 0f, 180f, false, p)
        }
        true
    }
}

// ---- hats & headwear -----------------------------------------------------------------------------

private fun GenReg.headDecals3() {
    decal(
        EffectType.PIRATE_HAT, "Pirate hat", "A black tricorn pirate hat with gold trim and a skull. Arr!",
        hatParams(tilt = -6f) + listOf(ch("emblem", "Emblem", 0, "Skull", "Star", "Heart", "None"), lineW(), lineSoft()), "Head top", listOf(col("color", "Hat", 0xFF1E1E24), col("trim", "Trim", 0xFFFFC21A)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.25f + p("size") * 0.45f); val x = hd.x; val y = hd.y
        dcTurned(c, p("tilt") + dcWob(4f), x, y) {
            val path = Path(); path.moveTo(x - s, y); path.quadTo(x - s * 0.9f, y - s * 0.7f, x - s * 0.5f, y - s * 0.55f)
            path.quadTo(x, y - s * 1.0f, x + s * 0.5f, y - s * 0.55f); path.quadTo(x + s * 0.9f, y - s * 0.7f, x + s, y)
            path.quadTo(x, y - s * 0.25f, x - s, y); path.close()
            dcShape(c, p, path, col("color"), s * 0.05f, col("trim"))
            val emblem = i("emblem")
            if (emblem == 0) {
                fill(p, -1); c.drawCircle(x, y - s * 0.5f, s * 0.13f, p); c.drawRect(x - s * 0.07f, y - s * 0.42f, x + s * 0.07f, y - s * 0.33f, p)
                stroke(p, -1, s * 0.04f); c.drawLine(x - s * 0.2f, y - s * 0.38f, x + s * 0.2f, y - s * 0.25f, p); c.drawLine(x + s * 0.2f, y - s * 0.38f, x - s * 0.2f, y - s * 0.25f, p)
                fill(p, col("color")); c.drawCircle(x - s * 0.05f, y - s * 0.52f, s * 0.035f, p); c.drawCircle(x + s * 0.05f, y - s * 0.52f, s * 0.035f, p)
            } else if (emblem < 3) {
                val mark = Path(); fill(p, col("trim")); dcMark(mark, emblem, x, y - s * 0.46f, s * 0.17f); c.drawPath(mark, p)
            }
        }
        true
    }
    decal(
        EffectType.VIKING_HELMET, "Viking helmet", "A round metal helmet with two big horns.",
        hatParams(label = "Helmet size") + scl("horn", "Horn size", 2f, 0f), "Head top",
        listOf(col("color", "Helmet", 0xFF9AA3AE), col("horns", "Horns", 0xFFF2E8D0)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.1f); val s = rad * (0.22f + p("size") * 0.45f); val x = hd.x; val y = hd.y
        dcTurned(c, p("tilt") + dcWob(4f), x, y) {
            val path = Path()
            for (side in DC_SIDES) {
                path.reset(); path.moveTo(x + side * s * 0.5f, y - s * 0.2f)
                path.quadTo(x + side * s * 1.0f, y - s * 0.3f, x + side * s * 1.05f, y - s * 0.95f)
                path.quadTo(x + side * s * 0.8f, y - s * 0.45f, x + side * s * 0.45f, y - s * 0.45f); path.close()
                val hk = p("horn")
                if (hk <= 0f) continue
                c.save(); if (hk != 1f) c.scale(hk, hk, x + side * s * 0.47f, y - s * 0.33f)
                dcShape(c, p, path, col("horns"), s * 0.03f)
                c.restore()
            }
            fill(p, col("color")); c.drawArc(RectF(x - s * 0.6f, y - s * 0.65f, x + s * 0.6f, y + s * 0.55f), 180f, 180f, true, p)
            fill(p, dcInk(col("color"), 0.25f)); c.drawRect(x - s * 0.62f, y - s * 0.12f, x + s * 0.62f, y + s * 0.04f, p)
            c.drawRect(x - s * 0.06f, y - s * 0.65f, x + s * 0.06f, y - s * 0.1f, p)
            fill(p, mix(col("color"), -1, 0.4f)); for (k in -2..2) c.drawCircle(x + k * s * 0.25f, y - s * 0.04f, s * 0.03f, p)
        }
        true
    }
    decal(
        EffectType.TIARA, "Tiara", "A sparkling silver tiara with gems.",
        listOf(size("Tiara size", 0.4f), speed("Sparkles", 0, 6, 2), n("points", "Points", 2, 8, 4, TrackHint.PLAIN), scl("height", "Height", 2.5f, 0.3f), ang("tilt", "Tilt", 0f)), "Head top",
        listOf(col("color", "Silver", 0xFFDDE3EA), col("gem", "Gem", 0xFFFF4FA0)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.06f); val s = rad * (0.2f + p("size") * 0.4f); val x = hd.x; val y = hd.y
        val tilt = p("tilt"); val tall = p("height")
        if (tilt != 0f) { c.save(); c.rotate(tilt, x, y) }
        val path = Path(); path.moveTo(x - s, y)
        val seg = i("points") * 2
        for (k in 0..seg) { val q = k / seg.toFloat(); val px = x - s + 2f * s * q; val hh = if (k % 2 == 0) s * (0.25f + 0.35f * (1f - abs(q - 0.5f) * 2f)) else s * 0.12f; path.lineTo(px, y - hh * tall) }
        path.lineTo(x + s, y); path.quadTo(x, y - s * 0.1f, x - s, y); path.close()
        dcShape(c, p, path, col("color"), s * 0.03f, 0xFF7A808C.toInt())
        val gm = Path(); val gy = if (tall == 1f) 0f else s * 0.4f * (tall - 1f)
        dcShape(c, p, dcPoly(gm, x, y - s * 0.55f - gy, x + s * 0.1f, y - s * 0.4f - gy, x, y - s * 0.25f - gy, x - s * 0.1f, y - s * 0.4f - gy), col("gem"), s * 0.02f, -1)
        if (sp != 0) {
            val st = Path()
            for (k in 0..2) {
                val gl = dcBump(fr(sp * t + k / 3f), 0f, 0.25f)
                if (gl > 0f) { fill(p, fade(-1, gl)); star(st, x + (k - 1) * s * 0.55f, y - s * (0.45f - abs(k - 1) * 0.15f) * tall, s * 0.15f * gl, 4, 0.2f); c.drawPath(st, p) }
            }
        }
        if (tilt != 0f) c.restore()
        true
    }
    decal(
        EffectType.HAIR_BOW, "Hair bow", "A big cute bow on the side of the head, bouncing.",
        listOf(size("Bow size", 0.4f), ang("tilt", "Tilt", -15f), speed("Bounces", 0, 8, 2), b("dots", "Polka dots", false), scl("tails", "Ribbon ends", 2.5f, 0f)), "Where it sits",
        listOf(col("color", "Bow", 0xFFFF5C9A)),
    ) { c, p ->
        val an = anchorAt(0.72f, 0.06f); val s = rad * (0.12f + p("size") * 0.25f); val x = an.x; val y = an.y; val cc = col("color")
        val sc = if (sp == 0) 1f else 1f + 0.08f * abs(osc(sp))
        dcTurned(c, p("tilt"), x, y) {
            dcScaled(c, sc, 2f - sc, x, y) {
                val path = Path()
                for (side in DC_SIDES) {
                    val tl = p("tails")
                    if (tl > 0f) {
                        path.reset(); path.moveTo(x, y); path.lineTo(x + side * s * 0.4f, y + s * 0.9f * tl); path.lineTo(x + side * s * 0.15f, y + s * 0.8f * tl); path.close()
                        dcShape(c, p, path, dcInk(cc, 0.15f), s * 0.04f)
                    }
                    path.reset(); path.moveTo(x, y)
                    path.cubicTo(x + side * s * 0.6f, y - s * 0.7f, x + side * s * 1.1f, y - s * 0.3f, x + side * s * 1.0f, y)
                    path.cubicTo(x + side * s * 1.1f, y + s * 0.3f, x + side * s * 0.6f, y + s * 0.7f, x, y); path.close()
                    dcShape(c, p, path, cc, s * 0.05f)
                    if (i("dots") == 1) {
                        fill(p, mix(cc, -1, 0.8f))
                        c.drawCircle(x + side * s * 0.55f, y - s * 0.22f, s * 0.08f, p); c.drawCircle(x + side * s * 0.82f, y + s * 0.06f, s * 0.07f, p); c.drawCircle(x + side * s * 0.52f, y + s * 0.24f, s * 0.07f, p)
                    }
                }
                dcBall(c, p, x, y, s * 0.2f, cc)
            }
        }
        true
    }
    decal(
        EffectType.JESTER_HAT, "Jester hat", "A three-pointed jester hat with jingling bells.",
        hatParams() + listOf(scl("droop", "Point length", 1.8f, 0.5f), b("bells", "Bells", true)), "Head top",
        listOf(col("a", "Color 1", 0xFFE53935), col("b", "Color 2", 0xFF3949AB), col("bell", "Bells", 0xFFFFC21A)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.06f); val s = rad * (0.22f + p("size") * 0.45f); val x = hd.x; val y = hd.y
        dcTurned(c, p("tilt"), x, y) {
            val path = Path()
            for (k in -1..1) {
                val bl = x - s * 0.6f + (k + 1) * s * 0.4f; val br = bl + s * 0.4f
                val dk = p("droop")
                val tx = x + k * s * 0.95f * dk + dcWob(s * 0.1f, sp, k * 0.2f); val ty = y - s * (1.0f - 0.3f * abs(k)) * dk + (if (k != 0) s * 0.3f else 0f)
                path.reset(); path.moveTo(bl, y - s * 0.1f); path.quadTo((bl + tx) / 2f - s * 0.1f, ty + s * 0.2f, tx, ty)
                path.quadTo((br + tx) / 2f + s * 0.1f, ty + s * 0.4f, br, y - s * 0.1f); path.close()
                dcShape(c, p, path, if (k == 0) col("b") else col("a"), s * 0.03f)
                if (i("bells") == 1) dcBall(c, p, tx, ty, s * 0.09f, col("bell"))
            }
            fill(p, col("bell")); c.drawRoundRect(x - s * 0.65f, y - s * 0.18f, x + s * 0.65f, y + s * 0.02f, s * 0.08f, s * 0.08f, p)
        }
        true
    }
    decal(
        EffectType.BERET, "Beret", "A soft tilted beret with a little stem. Très chic.",
        hatParams(tilt = -14f) + listOf(b("flip", "Leans right", false), lineW(), lineSoft()), "Head top", listOf(col("color", "Beret", 0xFFB3122E)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.08f); val s = rad * (0.22f + p("size") * 0.45f); val x = hd.x; val y = hd.y; val cc = col("color")
        dcTurned(c, p("tilt") + dcWob(3f), x, y) {
            if (i("flip") == 1) c.scale(-1f, 1f, x, y)
            val path = Path(); path.addOval(RectF(x - s * 0.8f, y - s * 0.55f, x + s * 0.7f, y + s * 0.05f), Path.Direction.CW)
            dcShape(c, p, path, cc, s * 0.03f)
            fill(p, mix(cc, -1, 0.15f)); c.drawOval(x - s * 0.6f, y - s * 0.5f, x + s * 0.2f, y - s * 0.3f, p)
            stroke(p, dcInk(cc), s * 0.06f); c.drawLine(x - s * 0.05f, y - s * 0.55f, x + s * 0.02f, y - s * 0.7f, p)
        }
        true
    }
    decal(
        EffectType.FEZ, "Fez", "A little red fez with a swinging black tassel.",
        hatParams(tilt = 8f) + listOf(scl("height", "Height", 1.8f, 0.5f), scl("cord", "Tassel length", 2.2f, 0.3f), lineW(), lineSoft()), "Head top", listOf(col("color", "Fez", 0xFFC62828), col("tassel", "Tassel", 0xFF1A1A1A)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.18f + p("size") * 0.35f); val x = hd.x; val y = hd.y; val cc = col("color")
        dcTurned(c, p("tilt"), x, y) {
            val tall = s * 0.75f * p("height")
            val path = Path(); dcPoly(path, x - s * 0.45f, y, x - s * 0.33f, y - tall, x + s * 0.33f, y - tall, x + s * 0.45f, y)
            dcShape(c, p, path, cc, s * 0.03f)
            fill(p, dcInk(cc, 0.2f)); c.drawOval(x - s * 0.33f, y - tall - s * 0.07f, x + s * 0.33f, y - tall + s * 0.07f, p)
            val sw = 0.3f + (if (sp == 0) 0f else 0.35f * osc(sp))
            val ex = x + s * 0.3f + s * 0.4f * sin(sw) * p("cord"); val ey = y - tall + s * 0.45f * cos(sw) * p("cord")
            stroke(p, col("tassel"), s * 0.04f); c.drawLine(x, y - tall - s * 0.03f, x + s * 0.3f, y - tall, p); c.drawLine(x + s * 0.3f, y - tall, ex, ey, p)
            fill(p, col("tassel")); c.drawCircle(ex, ey, s * 0.06f, p)
        }
        true
    }
    decal(
        EffectType.STRAW_HAT, "Straw hat", "A wide summer straw hat with a red band.",
        hatParams(tilt = 5f) + listOf(scl("brim", "Brim width", 1.6f, 0.55f), b("flower", "Flower", false), lineW(), lineSoft()), "Head top", listOf(col("color", "Straw", 0xFFF2C66B), col("band", "Band", 0xFFD7263D)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.07f); val s = rad * (0.25f + p("size") * 0.5f); val x = hd.x; val y = hd.y; val cc = col("color")
        dcTurned(c, p("tilt") + dcWob(4f), x, y) {
            val brim = Path(); val bw = s * 1.05f * p("brim")
            brim.addOval(RectF(x - bw, y - s * 0.25f, x + bw, y + s * 0.12f), Path.Direction.CW)
            dcShape(c, p, brim, cc, s * 0.03f)
            val crown = Path(); crown.addArc(RectF(x - s * 0.5f, y - s * 0.75f, x + s * 0.5f, y + s * 0.2f), 180f, 180f); crown.close()
            dcShape(c, p, crown, cc, s * 0.03f)
            fill(p, col("band")); c.drawRect(x - s * 0.5f, y - s * 0.22f, x + s * 0.5f, y - s * 0.08f, p)
            stroke(p, dcInk(cc, 0.2f), s * 0.015f)
            for (k in 1..3) c.drawArc(RectF(x - s * 0.5f, y - s * 0.75f + k * s * 0.1f, x + s * 0.5f, y + s * 0.2f), 200f, 140f, false, p)
            if (i("flower") == 1) dcFlower(c, p, x + s * 0.36f, y - s * 0.17f, s * 0.36f, -1, 0xFFFFD23F.toInt(), 0.3f)
        }
        true
    }
    decal(
        EffectType.HARD_HAT, "Hard hat", "A yellow construction hard hat. Safety first!",
        hatParams() + listOf(b("lamp", "Head lamp", false), lineW(), lineSoft()), "Head top", listOf(col("color", "Hat", 0xFFFFC400)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.07f); val s = rad * (0.22f + p("size") * 0.45f); val x = hd.x; val y = hd.y; val cc = col("color")
        dcTurned(c, p("tilt") + dcWob(3f), x, y) {
            val dome = Path(); dome.addArc(RectF(x - s * 0.6f, y - s * 0.75f, x + s * 0.6f, y + s * 0.45f), 180f, 180f); dome.close()
            dcShape(c, p, dome, cc, s * 0.03f)
            fill(p, dcInk(cc, 0.12f)); c.drawRoundRect(x - s * 0.12f, y - s * 0.72f, x + s * 0.12f, y - s * 0.05f, s * 0.06f, s * 0.06f, p)
            fill(p, cc); c.drawRoundRect(x - s * 0.8f, y - s * 0.12f, x + s * 0.8f, y + s * 0.04f, s * 0.08f, s * 0.08f, p)
            stroke(p, dcInk(cc), s * 0.03f); c.drawRoundRect(x - s * 0.8f, y - s * 0.12f, x + s * 0.8f, y + s * 0.04f, s * 0.08f, s * 0.08f, p)
            fill(p, 0x55FFFFFF); c.drawOval(x - s * 0.45f, y - s * 0.6f, x - s * 0.25f, y - s * 0.3f, p)
            if (i("lamp") == 1) {
                fill(p, 0x55FFF4A0); c.drawCircle(x, y - s * 0.4f, s * 0.3f, p)
                fill(p, 0xFF3A3A42.toInt()); c.drawCircle(x, y - s * 0.4f, s * 0.17f, p)
                fill(p, 0xFFFFF4A0.toInt()); c.drawCircle(x, y - s * 0.4f, s * 0.12f, p)
            }
        }
        true
    }
    decal(
        EffectType.NINJA_HEADBAND, "Ninja headband", "A headband across the forehead with its tails fluttering.",
        listOf(size("Band width", 0.4f), speed("Flutters", 0, 8, 3), ch("tails", "Tails", 0, "Right", "Left"), scl("len", "Tail length", 2.2f, 0f), b("badge", "Plate", true), lineW(), lineSoft()), "Forehead",
        listOf(col("color", "Band", 0xFF1F3A93), col("plate", "Plate", 0xFFC9CDD6)), lean = 0.5f to 0.22f,
    ) { c, p ->
        val fh = anchorAt(0.5f, 0.22f); val wd = bounds.width() * 0.42f; val bh = rad * (0.06f + p("size") * 0.08f); val cc = col("color")
        val path = Path(); path.moveTo(fh.x - wd, fh.y); path.quadTo(fh.x, fh.y - bh * 0.8f, fh.x + wd, fh.y)
        path.lineTo(fh.x + wd, fh.y + bh); path.quadTo(fh.x, fh.y + bh * 0.2f, fh.x - wd, fh.y + bh); path.close()
        dcShape(c, p, path, cc, bh * 0.08f)
        if (i("badge") == 1) {
            fill(p, col("plate")); c.drawRoundRect(fh.x - bh * 1.3f, fh.y - bh * 0.25f, fh.x + bh * 1.3f, fh.y + bh * 0.75f, bh * 0.15f, bh * 0.15f, p)
            stroke(p, dcInk(col("plate"), 0.4f), bh * 0.08f); c.drawLine(fh.x - bh * 0.6f, fh.y + bh * 0.25f, fh.x + bh * 0.6f, fh.y + bh * 0.25f, p)
        }
        val tl = p("len")
        c.save(); if (i("tails") == 1) c.scale(-1f, 1f, fh.x, fh.y)
        for (k in 0..1) {
            if (tl <= 0f) break
            val tail = Path(); val x0 = fh.x + wd; val y0 = fh.y + bh * 0.5f
            tail.moveTo(x0, y0 - bh * 0.4f)
            for (j in 1..8) { val q = j / 8f; tail.lineTo(x0 + q * wd * 0.8f * tl, y0 + q * bh * (2f + k * 1.5f) + bh * 0.6f * sin(TAU * (q * 1.5f - sp * t) + k)) }
            for (j in 8 downTo 0) { val q = j / 8f; tail.lineTo(x0 + q * wd * 0.8f * tl, y0 + bh * 0.5f + q * bh * (2f + k * 1.5f) + bh * 0.6f * sin(TAU * (q * 1.5f - sp * t) + k)) }
            tail.close(); dcShape(c, p, tail, cc, bh * 0.06f)
        }
        c.restore()
        true
    }
    decal(
        EffectType.SPACE_HELMET, "Space helmet", "A round glass astronaut helmet with a collar ring.",
        listOf(size("Helmet size", 0.5f), speed("Glints", 0, 4, 1), b("antenna", "Antenna", false), lineW(), lineSoft()), "Head", listOf(col("color", "Collar", 0xFFE6E9EE), col("glass", "Glass", 0xFFBFE6FF)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.38f); val r = rad * (0.45f + p("size") * 0.5f)
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(hd.x, hd.y, r, intArrayOf(withA(col("glass"), 0x10), withA(col("glass"), 0x40), withA(col("glass"), 0x80)), floatArrayOf(0f, 0.8f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(hd.x, hd.y, r, p); p.shader = null
        stroke(p, 0xAAFFFFFF.toInt(), r * 0.03f); c.drawCircle(hd.x, hd.y, r, p)
        stroke(p, 0xCCFFFFFF.toInt(), r * 0.06f); c.drawArc(RectF(hd.x - r * 0.8f, hd.y - r * 0.8f, hd.x + r * 0.8f, hd.y + r * 0.8f), 200f, 50f, false, p)
        val cl0 = col("color")
        if (i("antenna") == 1) {
            stroke(p, cl0, r * 0.04f); c.drawLine(hd.x + r * 0.5f, hd.y - r * 0.86f, hd.x + r * 0.75f, hd.y - r * 1.2f, p)
            dcBall(c, p, hd.x + r * 0.75f, hd.y - r * 1.2f, r * 0.09f, 0xFFE53935.toInt())
        }
        fill(p, cl0); c.drawRoundRect(hd.x - r * 0.75f, hd.y + r * 0.78f, hd.x + r * 0.75f, hd.y + r * 1.05f, r * 0.1f, r * 0.1f, p)
        stroke(p, dcInk(cl0, 0.3f), r * 0.02f); c.drawRoundRect(hd.x - r * 0.75f, hd.y + r * 0.78f, hd.x + r * 0.75f, hd.y + r * 1.05f, r * 0.1f, r * 0.1f, p)
        if (sp != 0) {
            val gl = dcBump(fr(sp * t), 0f, 0.3f)
            if (gl > 0f) { fill(p, fade(-1, gl)); val st = Path(); star(st, hd.x + r * 0.5f, hd.y - r * 0.55f, r * 0.15f * gl, 4, 0.2f); c.drawPath(st, p) }
        }
        true
    }
    decal(
        EffectType.FOX_EARS, "Fox ears", "Tall orange fox ears with fluffy white insides, twitching.",
        listOf(size("Ear size", 0.4f), gapParam(0.5f, "Ear distance"), speed("Twitches", 0, 6, 2), scl("len", "Ear length", 1.8f, 0.5f)), "Head top",
        listOf(col("fur", "Fur", 0xFFF07A1E), col("inner", "Inside", 0xFFFFF4E8), col("tip", "Tips", 0xFF2A1A10)), lean = 0.5f to 0.05f,
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.15f + p("size") * 0.3f); val g = bounds.width() * (0.12f + p("gap") * 0.25f)
        val path = Path()
        for ((ix, side) in DC_SIDES.withIndex()) {
            val bx = hd.x + side * g; val tw = if (sp == 0) 0f else 12f * dcBump(fr(sp * t + ix * 0.4f), 0f, 0.12f)
            dcTurned(c, side * (8f + tw), bx, hd.y) {
                if (p("len") != 1f) c.scale(1f, p("len"), bx, hd.y)
                dcShape(c, p, dcPoly(path, bx - s * 0.5f, hd.y + s * 0.15f, bx + side * s * 0.1f, hd.y - s * 1.3f, bx + s * 0.5f, hd.y + s * 0.15f), col("fur"), s * 0.05f)
                fill(p, col("inner")); c.drawPath(dcPoly(path, bx - s * 0.25f, hd.y + s * 0.05f, bx + side * s * 0.06f, hd.y - s * 0.85f, bx + s * 0.25f, hd.y + s * 0.05f), p)
                fill(p, col("tip")); c.drawPath(dcPoly(path, bx + side * s * 0.1f, hd.y - s * 1.3f, bx + side * s * 0.1f - s * 0.12f, hd.y - s * 1.0f, bx + side * s * 0.1f + s * 0.12f, hd.y - s * 1.0f), p)
            }
        }
        true
    }
    decal(
        EffectType.DINO_SPIKES, "Dino spikes", "A row of dinosaur spikes along the top of the head.",
        listOf(size("Spike size", 0.4f), n("count", "Spikes", 3, 9, 5, TrackHint.PLAIN), speed("Wiggles", 0, 8, 1), scl("width", "Row width", 1.6f, 0.4f), f("curve", "Curve", -2f, 3f, 1f, TrackHint.HEIGHT, "×%.2f"), ang("tilt", "Tilt", 0f)), "Head top",
        listOf(col("color", "Spikes", 0xFF5BC236)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.06f); val ns = i("count"); val wd = bounds.width() * 0.35f * p("width"); val s = rad * (0.08f + p("size") * 0.18f)
        val path = Path(); val tilt = p("tilt")
        if (tilt != 0f) { c.save(); c.rotate(tilt, hd.x, hd.y) }
        for (k in 0 until ns) {
            val q = (k + 0.5f) / ns; val x = hd.x - wd + 2f * wd * q; val y = hd.y + 4f * (q - 0.5f) * (q - 0.5f) * s * 1.5f * p("curve")
            val hh = s * (1.2f - 0.6f * abs(q - 0.5f) * 2f) * (1f + (if (sp == 0) 0f else 0.1f * osc(sp, q)))
            val bw = wd / ns
            dcShape(c, p, dcPoly(path, x - bw, y + s * 0.1f, x + bw * 0.2f, y - hh, x + bw, y + s * 0.1f), col("color"), s * 0.06f)
        }
        if (tilt != 0f) c.restore()
        true
    }
    decal(
        EffectType.HEAD_SPROUT, "Head sprout", "A little sprout growing out of the head, swaying.",
        listOf(size("Sprout size", 0.4f), speed("Sways", 0, 6, 2), ch("top", "Grows", 0, "Two leaves", "A flower", "A bud"), lineW(), lineSoft()), "Head top", listOf(col("color", "Leaves", 0xFF5DBB63), col("bloom", "Bloom", 0xFFFF8FB1)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.03f); val s = rad * (0.12f + p("size") * 0.25f); val cc = col("color")
        dcTurned(c, dcWob(12f), hd.x, hd.y) {
            val tx = hd.x; val ty = hd.y - s
            stroke(p, dcInk(cc, 0.2f), s * 0.08f); val st = Path(); st.moveTo(hd.x, hd.y); st.quadTo(hd.x + s * 0.15f, hd.y - s * 0.5f, tx, ty); c.drawPath(st, p)
            val path = Path()
            val top = i("top")
            if (top == 1) dcFlower(c, p, tx, ty, s * 1.1f, col("bloom"), 0xFFFFD23F.toInt(), 0.3f)
            if (top == 2) dcBall(c, p, tx, ty - s * 0.12f, s * 0.24f, col("bloom"))
            for (side in DC_SIDES) {
                if (top != 0) break
                path.reset(); path.moveTo(tx, ty); path.quadTo(tx + side * s * 0.4f, ty - s * 0.5f, tx + side * s * 0.9f, ty - s * 0.2f)
                path.quadTo(tx + side * s * 0.4f, ty + s * 0.15f, tx, ty); path.close()
                dcShape(c, p, path, cc, s * 0.04f)
                stroke(p, dcInk(cc, 0.3f), s * 0.03f); c.drawLine(tx, ty, tx + side * s * 0.7f, ty - s * 0.18f, p)
            }
        }
        true
    }
    decal(
        EffectType.ELF_EARS, "Elf ears", "Long pointy elf ears on the sides of the head, wiggling.",
        listOf(size("Ear size", 0.4f), gapParam(0.6f, "Ear distance"), speed("Wiggles", 0, 6, 1), scl("len", "Length", 1.8f, 0.5f), b("ring", "Earrings", false), lineW(), lineSoft()), "Head",
        listOf(col("color", "Skin", 0xFFF2C4A0)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.4f); val s = rad * (0.12f + p("size") * 0.25f); val g = bounds.width() * (0.25f + p("gap") * 0.2f); val cc = col("color")
        val path = Path()
        for ((ix, side) in DC_SIDES.withIndex()) {
            val x = hd.x + side * g
            dcTurned(c, side * dcWob(8f, sp, ix * 0.5f), x, hd.y) {
                if (p("len") != 1f) c.scale(p("len"), p("len"), x, hd.y)
                path.reset(); path.moveTo(x, hd.y - s * 0.3f); path.quadTo(x + side * s * 0.6f, hd.y - s * 0.5f, x + side * s * 1.3f, hd.y - s * 0.9f)
                path.quadTo(x + side * s * 0.8f, hd.y + s * 0.1f, x, hd.y + s * 0.4f); path.close()
                dcShape(c, p, path, cc, s * 0.05f, dcInk(cc, 0.3f))
                stroke(p, dcInk(cc, 0.15f), s * 0.05f); c.drawLine(x + side * s * 0.15f, hd.y, x + side * s * 0.8f, hd.y - s * 0.5f, p)
                if (i("ring") == 1) { stroke(p, 0xFFFFC21A.toInt(), s * 0.09f); c.drawCircle(x + side * s * 0.3f, hd.y + s * 0.42f, s * 0.18f, p) }
            }
        }
        true
    }
}

// ---- accessories ---------------------------------------------------------------------------------

private fun GenReg.wearDecals3() {
    decal(
        EffectType.ROUND_GLASSES, "Round glasses", "Thin round golden glasses with a glint.",
        listOf(size("Lens size", 0.4f), gapParam(), speed("Glints", 0, 4, 1), ch("lens", "Lenses", 0, "Clear", "Dark", "Rose", "Blue", "Amber"), lineW(), lineSoft()), "Between the eyes", listOf(col("color", "Frames", 0xFFC9A13A)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.08f + p("size") * 0.18f); val cc = col("color")
        for (side in DC_SIDES) {
            val x = e.x + side * g
            fill(p, when (i("lens")) { 1 -> 0xE6101418.toInt(); 2 -> 0x88FF5C9A.toInt(); 3 -> 0x883D8BFF.toInt(); 4 -> 0x99FFA51E.toInt(); else -> 0x22CDEBFF }); c.drawCircle(x, e.y, s, p)
            stroke(p, cc, s * 0.1f); c.drawCircle(x, e.y, s, p)
            c.drawLine(x + side * s, e.y - s * 0.1f, x + side * s * 1.5f, e.y - s * 0.3f, p)
            if (sp != 0) {
                val gl = dcBump(fr(sp * t), 0f, 0.3f)
                if (gl > 0f) { stroke(p, fade(-1, 0.8f * gl), s * 0.12f); c.drawArc(RectF(x - s * 0.7f, e.y - s * 0.7f, x + s * 0.7f, e.y + s * 0.7f), 200f, 60f, false, p) }
            }
        }
        stroke(p, cc, s * 0.1f); val br = Path(); br.moveTo(e.x - g + s, e.y); br.quadTo(e.x, e.y - s * 0.4f, e.x + g - s, e.y); c.drawPath(br, p)
        true
    }
    decal(
        EffectType.STAR_GLASSES, "Star glasses", "Party glasses with big star-shaped lenses, pulsing.",
        listOf(size("Lens size", 0.4f), gapParam(), speed("Pulses", 0, 8, 2), n("points", "Points", 3, 10, 5, TrackHint.PLAIN), lineW(), lineSoft()), "Between the eyes",
        listOf(col("color", "Frames", 0xFFFF3DCB), col("lens", "Lenses", 0xFF7A2BFF)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.09f + p("size") * 0.2f) * (if (sp == 0) 1f else 1f + 0.08f * pulse())
        val path = Path()
        stroke(p, col("color"), s * 0.15f); c.drawLine(e.x - g + s * 0.6f, e.y - s * 0.2f, e.x + g - s * 0.6f, e.y - s * 0.2f, p)
        for (side in DC_SIDES) {
            star(path, e.x + side * g, e.y, s, i("points"), 0.55f)
            fill(p, fade(col("lens"), 0.75f)); c.drawPath(path, p)
            stroke(p, col("color"), s * 0.14f); c.drawPath(path, p)
        }
        true
    }
    decal(
        EffectType.SKI_GOGGLES, "Ski goggles", "Wide mirrored ski goggles with a strap and a shine sliding over.",
        listOf(size("Goggle size", 0.5f), speed("Shines", 0, 4, 1), ch("blend", "Mirror runs", 0, "Down", "Across", "Slanted"), lineW(), lineSoft()), "Between the eyes",
        listOf(col("a", "Mirror", 0xFFFF7A1A), col("b", "Mirror 2", 0xFF7A2BFF), col("strap", "Strap", 0xFF202028)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val wd = bounds.width() * (0.25f + p("size") * 0.2f); val hh = wd * 0.42f
        fill(p, col("strap")); c.drawRect(bounds.left + bounds.width() * 0.05f, e.y - hh * 0.25f, bounds.right - bounds.width() * 0.05f, e.y + hh * 0.25f, p)
        val r = RectF(e.x - wd, e.y - hh / 2f, e.x + wd, e.y + hh / 2f)
        fill(p, 0xFF2A2A30.toInt()); c.drawRoundRect(RectF(r.left - hh * 0.12f, r.top - hh * 0.12f, r.right + hh * 0.12f, r.bottom + hh * 0.12f), hh * 0.5f, hh * 0.5f, p)
        p.reset(); p.isAntiAlias = true
        p.shader = when (i("blend")) {
            1 -> LinearGradient(r.left, 0f, r.right, 0f, col("a"), col("b"), Shader.TileMode.CLAMP)
            2 -> LinearGradient(r.centerX() - hh, r.top, r.centerX() + hh, r.bottom, col("a"), col("b"), Shader.TileMode.CLAMP)
            else -> LinearGradient(0f, r.top, 0f, r.bottom, col("a"), col("b"), Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(r, hh * 0.45f, hh * 0.45f, p); p.shader = null
        if (sp != 0) {
            c.save(); c.clipRect(r)
            val gx = r.left - hh + fr(sp * t) * (r.width() + hh * 2f)
            stroke(p, 0x88FFFFFF.toInt(), hh * 0.25f); c.drawLine(gx - hh * 0.3f, r.bottom, gx + hh * 0.3f, r.top, p)
            c.restore()
        }
        true
    }
    decal(
        EffectType.HERO_MASK, "Hero mask", "A superhero eye mask with cut-out eyes.",
        listOf(size("Mask size", 0.5f), gapParam(), speed("Flutters", 0, 6, 0), scl("tails", "Tail length", 3f, 0f), lineW(), lineSoft()), "Between the eyes", listOf(col("color", "Mask", 0xFF1A1A1A)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.1f + p("size") * 0.15f); val cc = col("color")
        val mask = Path(); mask.moveTo(e.x - g - s * 1.6f, e.y - s * 0.3f)
        mask.quadTo(e.x - g, e.y - s * 1.3f, e.x, e.y - s * 0.5f); mask.quadTo(e.x + g, e.y - s * 1.3f, e.x + g + s * 1.6f, e.y - s * 0.3f)
        mask.quadTo(e.x + g + s * 0.8f, e.y + s * 1.2f, e.x, e.y + s * 0.4f); mask.quadTo(e.x - g - s * 0.8f, e.y + s * 1.2f, e.x - g - s * 1.6f, e.y - s * 0.3f); mask.close()
        for (side in DC_SIDES) { val h0 = Path(); h0.addOval(RectF(e.x + side * g - s * 0.6f, e.y - s * 0.4f, e.x + side * g + s * 0.6f, e.y + s * 0.35f), Path.Direction.CW); mask.op(h0, Path.Op.DIFFERENCE) }
        dcShape(c, p, mask, cc, s * 0.06f, mix(cc, -1, 0.25f))
        for (side in DC_SIDES) {
            val tl = p("tails")
            if (tl <= 0f) break
            val tx = e.x + side * (g + s * 1.6f); val w0 = dcWob(s * 0.25f, sp, if (side < 0f) 0f else 0.3f)
            stroke(p, cc, s * 0.2f); c.drawLine(tx, e.y - s * 0.2f, tx + side * s * 0.8f * tl, if (tl == 1f) e.y + s * 0.5f + w0 else e.y - s * 0.2f + s * 0.7f * tl + w0, p)
        }
        true
    }
    decal(
        EffectType.VR_HEADSET, "VR headset", "A chunky VR headset over the eyes with glowing lights.",
        listOf(size("Headset size", 0.5f), speed("Blinks", 0, 8, 2), n("lights", "Lights", 0, 7, 3, TrackHint.PLAIN), lineW(), lineSoft()), "Between the eyes",
        listOf(col("color", "Headset", 0xFFF4F4F8), col("glow", "Lights", 0xFF22D3EE)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val wd = bounds.width() * (0.25f + p("size") * 0.2f); val hh = wd * 0.5f; val cc = col("color")
        fill(p, 0xFF2A2A30.toInt()); c.drawRect(bounds.left + bounds.width() * 0.08f, e.y - hh * 0.15f, bounds.right - bounds.width() * 0.08f, e.y + hh * 0.15f, p)
        val r = RectF(e.x - wd, e.y - hh / 2f, e.x + wd, e.y + hh / 2f)
        fill(p, cc); c.drawRoundRect(r, hh * 0.3f, hh * 0.3f, p)
        stroke(p, dcInk(cc, 0.35f), hh * 0.04f); c.drawRoundRect(r, hh * 0.3f, hh * 0.3f, p)
        fill(p, 0xFF1A1A22.toInt()); c.drawRoundRect(r.left + hh * 0.15f, r.top + hh * 0.15f, r.right - hh * 0.15f, r.bottom - hh * 0.15f, hh * 0.2f, hh * 0.2f, p)
        val nl = i("lights")
        for (k in 0 until nl) {
            val on = if (sp == 0) 1f else 0.4f + 0.6f * dcBump(fr(sp * t + k / nl.toFloat()), 0f, 0.5f)
            val gap = hh * (if (nl <= 3) 0.4f else 1.2f / (nl - 1))
            fill(p, fade(col("glow"), on)); c.drawCircle(e.x + (k - (nl - 1) / 2f) * gap, e.y, hh * 0.08f, p)
        }
        true
    }
    decal(
        EffectType.PEARL_NECKLACE, "Pearl necklace", "A string of shiny pearls around the neck.",
        listOf(size("Necklace size", 0.5f), n("count", "Pearls", 7, 21, 13, TrackHint.PLAIN), n("strands", "Strands", 1, 3, 1, TrackHint.PLAIN), scl("sag", "Drop", 2.5f, 0.2f)), "Neck", listOf(col("color", "Pearls", 0xFFF6F1EA)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.88f); val wd = bounds.width() * (0.15f + p("size") * 0.2f); val np = i("count"); val r = wd * 1.4f / np
        for (j in 0 until i("strands")) for (k in 0 until np) {
            val q = k / (np - 1f); val x = n0.x - wd + 2f * wd * q; val y = n0.y - wd * 0.25f + 4f * q * (1f - q) * wd * 0.45f * p("sag") * (1f + 0.55f * j)
            dcBall(c, p, x, y, r * (0.85f + 0.15f * (1f - abs(q - 0.5f) * 2f)), col("color"))
        }
        true
    }
    decal(
        EffectType.SCARF, "Scarf", "A striped knitted scarf around the neck, its end swaying.",
        listOf(size("Scarf size", 0.5f), speed("Sways", 0, 6, 1), n("stripes", "Stripes", 0, 8, 3, TrackHint.PLAIN), scl("len", "End length", 2f, 0.3f), lineW(), lineSoft()), "Neck",
        listOf(col("a", "Scarf", 0xFFD7263D), col("b", "Stripes", 0xFFF4F4F4)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.88f); val wd = bounds.width() * (0.2f + p("size") * 0.2f); val hh = wd * 0.3f
        val band = Path(); band.moveTo(n0.x - wd, n0.y - hh * 0.5f); band.quadTo(n0.x, n0.y + hh * 0.3f, n0.x + wd, n0.y - hh * 0.5f)
        band.lineTo(n0.x + wd, n0.y + hh * 0.5f); band.quadTo(n0.x, n0.y + hh * 1.3f, n0.x - wd, n0.y + hh * 0.5f); band.close()
        dcShape(c, p, band, col("a"), hh * 0.05f)
        val ex = n0.x + wd * 0.45f; val sw = dcWob(10f)
        dcTurned(c, sw, ex, n0.y + hh * 0.5f) {
            // (at 1 the end is 2.7 bands long)
            val r = RectF(ex - hh * 0.45f, n0.y + hh * 0.5f, ex + hh * 0.45f, n0.y + hh * (0.5f + 2.7f * p("len")))
            fill(p, col("a")); c.drawRect(r, p)
            fill(p, col("b")); val ns = i("stripes")
            for (k in 0 until ns) {
                val step = (if (ns == 3) 0.7f else 2.1f / ns) * p("len"); val top = 0.6f * p("len") + k * step
                c.drawRect(r.left, r.top + hh * top, r.right, r.top + hh * (top + step * 0.36f), p)
            }
            stroke(p, col("a"), hh * 0.08f); for (k in 0..4) { val fx = r.left + r.width() * k / 4f; c.drawLine(fx, r.bottom, fx, r.bottom + hh * 0.35f, p) }
        }
        true
    }
    decal(
        EffectType.NECKTIE, "Necktie", "A striped necktie under the chin, flapping.",
        listOf(size("Tie size", 0.4f), speed("Flaps", 0, 8, 1), ch("pattern", "Pattern", 0, "Stripes", "Dots", "Plain"), lineW(), lineSoft()), "Neck",
        listOf(col("color", "Tie", 0xFF1F3A93), col("stripe", "Stripes", 0xFFFFC21A)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.9f); val s = rad * (0.15f + p("size") * 0.3f); val cc = col("color")
        dcTurned(c, dcWob(8f), n0.x, n0.y) {
            val path = Path(); dcPoly(path, n0.x - s * 0.15f, n0.y + s * 0.2f, n0.x + s * 0.15f, n0.y + s * 0.2f, n0.x + s * 0.28f, n0.y + s * 1.3f, n0.x, n0.y + s * 1.55f, n0.x - s * 0.28f, n0.y + s * 1.3f)
            fill(p, cc); c.drawPath(path, p)
            c.save(); c.clipPath(path); stroke(p, col("stripe"), s * 0.06f)
            when (i("pattern")) {
                0 -> for (k in 0..6) c.drawLine(n0.x - s * 0.4f, n0.y + s * (0.2f + k * 0.25f), n0.x + s * 0.4f, n0.y + s * (0.45f + k * 0.25f), p)
                1 -> { fill(p, col("stripe")); for (k in 0..6) c.drawCircle(n0.x + (if (k % 2 == 0) -s else s) * 0.09f, n0.y + s * (0.35f + k * 0.17f), s * 0.045f, p) }
            }
            c.restore()
            stroke(p, dcInk(cc), s * 0.03f); c.drawPath(path, p)
            dcShape(c, p, dcPoly(Path(), n0.x - s * 0.2f, n0.y - s * 0.05f, n0.x + s * 0.2f, n0.y - s * 0.05f, n0.x + s * 0.13f, n0.y + s * 0.22f, n0.x - s * 0.13f, n0.y + s * 0.22f), dcInk(cc, 0.1f), s * 0.03f)
        }
        true
    }
    decal(
        EffectType.NECK_BANDANA, "Neck bandana", "A dotted bandana tied around the neck.",
        listOf(size("Bandana size", 0.4f), speed("Flutters", 0, 6, 0), n("count", "Dots", 0, 40, 12, TrackHint.PLAIN), scl("dot", "Dot size", 2.5f, 0.3f), lineW(), lineSoft()), "Neck",
        listOf(col("color", "Bandana", 0xFFD62828), col("dots", "Dots", 0xFFFFFFFF)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.86f); val s = rad * (0.2f + p("size") * 0.4f); val cc = col("color")
        dcTurned(c, dcWob(5f), n0.x, n0.y) {
            val path = Path(); path.moveTo(n0.x - s, n0.y); path.quadTo(n0.x, n0.y + s * 0.2f, n0.x + s, n0.y); path.lineTo(n0.x, n0.y + s * 0.9f); path.close()
            fill(p, cc); c.drawPath(path, p)
            c.save(); c.clipPath(path); fill(p, col("dots"))
            for (k in 0 until i("count")) c.drawCircle(n0.x + (hash(k, 1) - 0.5f) * s * 1.6f, n0.y + hash(k, 2) * s * 0.8f, s * 0.05f * p("dot"), p)
            c.restore()
            stroke(p, dcInk(cc), s * 0.03f); c.drawPath(path, p)
        }
        true
    }
    decal(
        EffectType.HOOP_EARRINGS, "Hoop earrings", "Big golden hoop earrings swinging on both sides.",
        listOf(size("Hoop size", 0.4f), gapParam(0.6f, "Ear distance"), speed("Swings", 0, 6, 2), ch("shape", "Shape", 0, "Hoops", "Stars", "Hearts", "Drops"), lineW(), lineSoft()), "Ears", listOf(col("color", "Gold", 0xFFFFC21A)),
    ) { c, p ->
        val ea = anchorAt(0.5f, 0.55f); val g = bounds.width() * (0.25f + p("gap") * 0.2f); val r = rad * (0.06f + p("size") * 0.14f)
        for ((ix, side) in DC_SIDES.withIndex()) {
            val x = ea.x + side * g
            dcTurned(c, dcWob(12f, sp, ix * 0.5f), x, ea.y) {
                val shape = i("shape")
                if (shape == 0) {
                    stroke(p, dcInk(col("color"), 0.3f), r * 0.2f); c.drawCircle(x, ea.y + r, r, p)
                    stroke(p, col("color"), r * 0.13f); c.drawCircle(x, ea.y + r, r, p)
                } else {
                    stroke(p, col("color"), r * 0.13f); c.drawLine(x, ea.y, x, ea.y + r * 0.9f, p)
                    val path = Path()
                    when (shape) {
                        1 -> star(path, x, ea.y + r * 1.6f, r * 0.85f, 5, 0.48f)
                        2 -> heart(path, x, ea.y + r * 1.55f, r * 0.7f)
                        else -> dcDrop(path, x, ea.y + r * 1.7f, r * 0.55f)
                    }
                    dcShape(c, p, path, col("color"), r * 0.1f)
                }
            }
        }
        true
    }
    decal(
        EffectType.LOLLIPOP, "Lollipop", "A swirly lollipop held in the mouth, its swirl turning.",
        listOf(size("Lollipop size", 0.4f), speed("Turns", 0, 4, 1), f("turns", "Swirl windings", 1f, 5f, 2.5f, TrackHint.PLAIN, "%.1f"), b("flip", "Other side", false), lineW(), lineSoft()), "Mouth",
        listOf(col("a", "Candy", 0xFFFF4FA0), col("b", "Swirl", 0xFFFFFFFF)),
    ) { c, p ->
        val m0 = anchorAt(0.55f, 0.72f); val s = rad * (0.1f + p("size") * 0.2f)
        val cx = m0.x + s * 1.1f * (if (i("flip") == 1) -1f else 1f); val cy = m0.y - s * 0.4f
        stroke(p, 0xFFF4F1E6.toInt(), s * 0.12f); c.drawLine(m0.x, m0.y, cx, cy, p)
        fill(p, col("a")); c.drawCircle(cx, cy, s * 0.5f, p)
        val path = Path(); dcSpiral(path, cx, cy, s * 0.48f, p("turns"), TAU * sp * t)
        stroke(p, col("b"), s * 0.1f); c.drawPath(path, p)
        stroke(p, dcInk(col("a"), 0.3f), s * 0.04f); c.drawCircle(cx, cy, s * 0.5f, p)
        true
    }
    decal(
        EffectType.SNORKEL, "Snorkel", "A diving mask over the eyes and a snorkel tube, bubbling.",
        listOf(size("Mask size", 0.5f), speed("Bubbles", 0, 6, 2), n("count", "Bubble count", 1, 9, 3, TrackHint.PLAIN), lineW(), lineSoft()), "Between the eyes",
        listOf(col("color", "Mask", 0xFF22B8CF), col("tube", "Tube", 0xFFFFD23F)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val wd = bounds.width() * (0.22f + p("size") * 0.2f); val hh = wd * 0.55f
        val r = RectF(e.x - wd, e.y - hh / 2f, e.x + wd, e.y + hh / 2f)
        fill(p, 0x40BFE6FF); c.drawRoundRect(r, hh * 0.35f, hh * 0.35f, p)
        stroke(p, col("color"), hh * 0.14f); c.drawRoundRect(r, hh * 0.35f, hh * 0.35f, p)
        val tx = r.right + hh * 0.15f
        stroke(p, col("tube"), hh * 0.16f); val tb = Path(); tb.moveTo(e.x + wd * 0.3f, e.y + hh * 1.1f); tb.quadTo(tx, e.y + hh * 1.2f, tx, e.y); tb.lineTo(tx, e.y - hh * 1.4f); c.drawPath(tb, p)
        val nb = i("count")
        if (sp != 0) for (k in 0 until nb) {
            val q = fr(sp * t + k / nb.toFloat()); stroke(p, fade(0xFFBFE6FF.toInt(), 1f - q), hh * 0.04f)
            c.drawCircle(tx + hh * 0.2f * sin(TAU * q), e.y - hh * 1.5f - q * hh * 1.5f, hh * (0.08f + 0.06f * q), p)
        }
        true
    }
    decal(
        EffectType.MEDAL, "Medal", "A gold medal on a ribbon around the neck, swinging.",
        listOf(size("Medal size", 0.4f), speed("Swings", 0, 6, 1), ch("emblem", "Emblem", 0, "Star", "Heart", "Number 1", "None")), "Neck",
        listOf(col("color", "Medal", 0xFFFFC21A), col("ribbon", "Ribbon", 0xFF2E7DFF)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.85f); val s = rad * (0.12f + p("size") * 0.25f)
        dcTurned(c, dcWob(8f), n0.x, n0.y - s) {
            val my = n0.y + s * 0.6f
            fill(p, col("ribbon")); c.drawPath(dcPoly(Path(), n0.x - s * 0.7f, n0.y - s, n0.x - s * 0.4f, n0.y - s, n0.x + s * 0.12f, my, n0.x - s * 0.12f, my), p)
            fill(p, dcInk(col("ribbon"), 0.2f)); c.drawPath(dcPoly(Path(), n0.x + s * 0.7f, n0.y - s, n0.x + s * 0.4f, n0.y - s, n0.x - s * 0.12f, my, n0.x + s * 0.12f, my), p)
            dcBall(c, p, n0.x, my + s * 0.3f, s * 0.42f, col("color"))
            val st = Path(); val emblem = i("emblem"); val ink = dcInk(col("color"), 0.25f)
            fill(p, ink)
            when (emblem) {
                0 -> { star(st, n0.x, my + s * 0.3f, s * 0.22f); c.drawPath(st, p) }
                1 -> { heart(st, n0.x, my + s * 0.3f, s * 0.19f); c.drawPath(st, p) }
                2 -> text(c, p, "1", n0.x, my + s * 0.3f, s * 0.5f, ink)
            }
        }
        true
    }
    decal(
        EffectType.CHOKER, "Choker", "A black choker around the neck with a little heart charm.",
        listOf(size("Charm size", 0.4f), speed("Swings", 0, 6, 1), ch("shape", "Charm", 0, "Heart", "Star", "Drop", "Bell", "None"), lineW(), lineSoft()), "Neck",
        listOf(col("color", "Band", 0xFF141414), col("charm", "Charm", 0xFFFF4FA0)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.85f); val wd = bounds.width() * 0.15f; val s = rad * (0.04f + p("size") * 0.08f)
        stroke(p, col("color"), s * 0.6f); val path = Path(); path.moveTo(n0.x - wd, n0.y - s); path.quadTo(n0.x, n0.y + s, n0.x + wd, n0.y - s); c.drawPath(path, p)
        dcTurned(c, dcWob(15f), n0.x, n0.y) {
            val shape = i("shape")
            if (shape != 4) {
                stroke(p, 0xFFC9CDD6.toInt(), s * 0.15f); c.drawCircle(n0.x, n0.y + s * 0.5f, s * 0.25f, p)
                when (shape) {
                    0 -> heart(path, n0.x, n0.y + s * 1.3f, s * 0.6f)
                    1 -> star(path, n0.x, n0.y + s * 1.35f, s * 0.7f, 5, 0.48f)
                    2 -> dcDrop(path, n0.x, n0.y + s * 1.6f, s * 0.45f)
                    else -> { path.reset(); path.addCircle(n0.x, n0.y + s * 1.25f, s * 0.55f, Path.Direction.CW) }
                }
                dcShape(c, p, path, col("charm"), s * 0.08f)
                if (shape == 3) { stroke(p, dcInk(col("charm")), s * 0.1f); c.drawLine(n0.x - s * 0.4f, n0.y + s * 1.4f, n0.x + s * 0.4f, n0.y + s * 1.4f, p) }
            }
        }
        true
    }
    decal(
        EffectType.EAR_FLOWER, "Flower behind the ear", "A big flower tucked behind the ear with a leaf.",
        listOf(size("Flower size", 0.4f), speed("Sways", 0, 6, 1), n("count", "Flowers", 1, 4, 1, TrackHint.PLAIN), b("flip", "Leaf to the left", false)), "Where it sits",
        listOf(col("color", "Petals", 0xFFFF6FA0), col("mid", "Middle", 0xFFFFD23F), col("leaf", "Leaf", 0xFF4CAF50)),
    ) { c, p ->
        val an = anchorAt(0.78f, 0.3f); val s = rad * (0.15f + p("size") * 0.3f)
        dcTurned(c, dcWob(8f), an.x, an.y) {
            c.save(); if (i("flip") == 1) c.scale(-1f, 1f, an.x, an.y)
            val lf = Path(); lf.moveTo(an.x, an.y); lf.quadTo(an.x + s * 0.5f, an.y + s * 0.1f, an.x + s * 0.8f, an.y + s * 0.5f); lf.quadTo(an.x + s * 0.3f, an.y + s * 0.5f, an.x, an.y); lf.close()
            dcShape(c, p, lf, col("leaf"), s * 0.03f)
            // smaller ones beside the first, drawn under it
            for (k in i("count") - 1 downTo 1) {
                val a = -0.4f - 1.5f * (k - 1)
                dcFlower(c, p, an.x + cos(a) * s * 0.62f, an.y + sin(a) * s * 0.62f, s * 0.65f, col("color"), col("mid"), k * 0.9f)
            }
            dcFlower(c, p, an.x, an.y, s, col("color"), col("mid"), 0.3f)
            c.restore()
        }
        true
    }
}
