package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.subspace.stickerlab.data.ModType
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
internal fun dcPoly(path: Path, vararg v: Float): Path {
    path.reset(); path.moveTo(v[0], v[1])
    var k = 2
    while (k + 1 < v.size) { path.lineTo(v[k], v[k + 1]); k += 2 }
    path.close(); return path
}

/** Fills [path] with [fillC] and outlines it ([w] wide, 0 = no outline) in [ink]. */
internal fun Gx.dcShape(c: Canvas, p: Paint, path: Path, fillC: Int, w: Float, ink: Int = dcInk(fillC)) {
    fill(p, fillC); c.drawPath(path, p)
    if (w > 0f) { stroke(p, ink, w); c.drawPath(path, p) }
}

/** A shaded ball (light from the top left). */
internal fun Gx.dcBall(c: Canvas, p: Paint, x: Float, y: Float, r: Float, cc: Int) {
    if (r <= 0.5f) return
    p.reset(); p.isAntiAlias = true
    p.shader = RadialGradient(x - r * 0.35f, y - r * 0.35f, r * 1.4f, intArrayOf(mix(cc, -1, 0.45f), cc, dcInk(cc, 0.35f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
    c.drawCircle(x, y, r, p); p.shader = null
}

/** A spiral of [turns] turns from ([x], [y]) out to [r], turned by [rot] radians. */
internal fun dcSpiral(path: Path, x: Float, y: Float, r: Float, turns: Float, rot: Float = 0f) {
    path.reset()
    val n = (turns * 24).toInt().coerceAtLeast(4)
    for (k in 0..n) {
        val q = k / n.toFloat(); val a = rot + TAU * turns * q; val rr = r * q
        if (k == 0) path.moveTo(x + cos(a) * rr, y + sin(a) * rr) else path.lineTo(x + cos(a) * rr, y + sin(a) * rr)
    }
}

/** Runs [body] clipped to the oval [r]. */
internal inline fun dcInOval(c: Canvas, r: RectF, body: () -> Unit) {
    val ov = Path(); ov.addOval(r, Path.Direction.CW)
    c.save(); c.clipPath(ov); body(); c.restore()
}

internal fun GenReg.decalFx3() {
    faceDecals3(); headDecals3(); wearDecals3()
}

// ---- face & eyes ---------------------------------------------------------------------------------

private fun GenReg.faceDecals3() {
    decal(
        ModType.ANGRY_BROWS, "Angry brows", "Thick furious eyebrows slanting down over the eyes, twitching.",
        listOf(size("Brow size", 0.4f), gapParam(), speed("Twitches", 0, 8, 2), lineW(), lineSoft()), "Between the eyes", listOf(col("color", "Brows", 0xFF2A1A10)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.07f + p("size") * 0.16f)
        val dy = if (sp == 0) 0f else -s * 0.2f * dcBump(fr(sp * t), 0f, 0.2f)
        stroke(p, col("color"), s * 0.4f)
        for (side in DC_SIDES) { val x = e.x + side * g; c.drawLine(x - side * s * 0.8f, e.y - s * 0.55f + dy, x + side * s * 0.9f, e.y - s * 1.25f + dy, p) }
        true
    }
    decal(
        ModType.WORRIED_BROWS, "Worried brows", "Eyebrows tilted up in the middle, nervously wobbling.",
        listOf(size("Brow size", 0.4f), gapParam(), speed("Wobbles", 0, 8, 3), lineW(), lineSoft()), "Between the eyes", listOf(col("color", "Brows", 0xFF2A1A10)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.07f + p("size") * 0.16f); val dy = dcWob(s * 0.1f)
        stroke(p, col("color"), s * 0.3f)
        val path = Path()
        for (side in DC_SIDES) {
            val x = e.x + side * g
            path.reset(); path.moveTo(x - side * s * 0.8f, e.y - s * 1.35f + dy)
            path.quadTo(x, e.y - s * 1.15f + dy, x + side * s * 0.9f, e.y - s * 0.85f - dy); c.drawPath(path, p)
        }
        true
    }
    decal(
        ModType.WHISKERS, "Whiskers", "Cat whiskers on both cheeks, twitching.",
        listOf(size("Length", 0.4f), gapParam(0.3f, "Distance"), speed("Twitches", 0, 8, 2), lineW(), lineSoft()), "Nose", listOf(col("color", "Whiskers", 0xFF1A1A1A)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.55f); val g = bounds.width() * (0.05f + p("gap") * 0.2f); val s = rad * (0.2f + p("size") * 0.4f)
        stroke(p, col("color"), u * 0.004f)
        for ((ix, side) in DC_SIDES.withIndex()) {
            val x0 = n0.x + side * g
            dcTurned(c, dcWob(6f, sp, ix * 0.5f), x0, n0.y) {
                for (k in -1..1) c.drawLine(x0, n0.y + k * s * 0.06f, x0 + side * s, n0.y + k * s * 0.22f - s * 0.05f, p)
            }
        }
        true
    }
    decal(
        ModType.ANIMAL_NOSE, "Animal nose", "A little pink animal nose with a ω mouth, sniffing.",
        listOf(size("Nose size", 0.4f), speed("Sniffs", 0, 8, 3), lineW(), lineSoft()), "Nose",
        listOf(col("color", "Nose", 0xFFFF8FAB), col("ink", "Mouth", 0xFF2A1A1A)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.52f); val s = rad * (0.05f + p("size") * 0.12f); val x = n0.x; val y = n0.y
        val sn = if (sp == 0) 1f else 1f + 0.08f * dcBump(fr(sp * t), 0f, 0.15f)
        stroke(p, col("ink"), s * 0.09f)
        c.drawLine(x, y + s * 0.3f, x, y + s * 0.55f, p)
        c.drawArc(RectF(x - s * 0.5f, y + s * 0.3f, x, y + s * 0.8f), 0f, 180f, false, p)
        c.drawArc(RectF(x, y + s * 0.3f, x + s * 0.5f, y + s * 0.8f), 0f, 180f, false, p)
        dcScaled(c, sn, sn, x, y) {
            val path = Path(); path.moveTo(x - s * 0.5f, y - s * 0.3f); path.quadTo(x, y - s * 0.45f, x + s * 0.5f, y - s * 0.3f)
            path.quadTo(x + s * 0.4f, y + s * 0.1f, x, y + s * 0.3f); path.quadTo(x - s * 0.4f, y + s * 0.1f, x - s * 0.5f, y - s * 0.3f); path.close()
            dcShape(c, p, path, col("color"), s * 0.06f)
            fill(p, 0xAAFFFFFF.toInt()); c.drawOval(x - s * 0.3f, y - s * 0.3f, x - s * 0.05f, y - s * 0.15f, p)
        }
        true
    }
    decal(
        ModType.SWIRL_CHEEKS, "Swirl cheeks", "Red cartoon swirls on the cheeks, spinning: flustered!",
        listOf(size("Swirl size", 0.4f), gapParam(0.5f, "Cheek distance"), speed("Spins", 0, 4, 1), lineW(), lineSoft()), "Between the cheeks",
        listOf(col("color", "Swirls", 0xFFFF4D6D)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.55f); val g = dcGap(); val s = rad * (0.05f + p("size") * 0.12f); val path = Path()
        stroke(p, col("color"), s * 0.15f)
        for (side in DC_SIDES) { dcSpiral(path, e.x + side * g, e.y, s, 2.5f, side * TAU * sp * t); c.drawPath(path, p) }
        true
    }
    decal(
        ModType.ANIME_SHINE, "Anime eye shine", "Big sparkly highlights in the eyes, twinkling.",
        listOf(size("Shine size", 0.4f), gapParam(), speed("Twinkles", 0, 8, 2)), "Between the eyes",
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.05f + p("size") * 0.12f)
        val tw = if (sp == 0) 1f else 0.8f + 0.2f * pulse(); val st = Path()
        fill(p, -1)
        for (side in DC_SIDES) {
            val x = e.x + side * g
            c.drawCircle(x + s * 0.25f, e.y - s * 0.25f, s * 0.3f * tw, p); c.drawCircle(x - s * 0.25f, e.y + s * 0.2f, s * 0.14f, p)
            star(st, x + s * 0.65f, e.y - s * 0.65f, s * 0.35f * tw, 4, 0.25f); c.drawPath(st, p)
        }
        true
    }
    decal(
        ModType.SHIFTY_EYES, "Shifty eyes", "Suspicious half-closed eyes darting left and right.",
        listOf(size("Eye size", 0.4f), gapParam(), speed("Darts", 0, 8, 2), lineW(), lineSoft()), "Between the eyes", listOf(col("lid", "Lids", 0xFFE8B48A)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.07f + p("size") * 0.16f)
        val dx = if (sp == 0) s * 0.45f else s * 0.45f * max(-1f, min(1f, osc(sp) * 2.5f))
        for (side in DC_SIDES) {
            val x = e.x + side * g; val r = RectF(x - s, e.y - s * 0.7f, x + s, e.y + s * 0.7f)
            fill(p, -1); c.drawOval(r, p)
            fill(p, DC_BLACK); c.drawCircle(x + dx, e.y + s * 0.1f, s * 0.38f, p)
            dcInOval(c, r) {
                fill(p, col("lid")); c.drawRect(r.left, r.top, r.right, e.y - s * 0.2f, p)
                stroke(p, DC_BLACK, s * 0.12f); c.drawLine(r.left, e.y - s * 0.2f, r.right, e.y - s * 0.2f, p)
            }
            stroke(p, DC_BLACK, s * 0.08f); c.drawOval(r, p)
        }
        true
    }
    decal(
        ModType.SLEEPY_LIDS, "Sleepy eyes", "Heavy eyelids drooping shut and blinking back open.",
        listOf(size("Eye size", 0.4f), gapParam(), speed("Droops", 0, 4, 1), lineW(), lineSoft()), "Between the eyes", listOf(col("lid", "Lids", 0xFFE8B48A)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.07f + p("size") * 0.16f)
        val droop = if (sp == 0) 0.55f else 0.45f + 0.4f * pulse()
        for (side in DC_SIDES) {
            val x = e.x + side * g; val r = RectF(x - s, e.y - s * 0.7f, x + s, e.y + s * 0.7f)
            fill(p, -1); c.drawOval(r, p)
            fill(p, DC_BLACK); c.drawCircle(x, e.y + s * 0.15f, s * 0.4f, p)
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
        ModType.EYELASHES, "Eyelashes", "Long curly lashes over the eyes, fluttering.",
        listOf(size("Lash size", 0.4f), gapParam(), speed("Flutters", 0, 8, 3), lineW(), lineSoft()), "Between the eyes", listOf(col("color", "Lashes", 0xFF141414)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.07f + p("size") * 0.16f)
        val fl = if (sp == 0) 1f else 0.75f + 0.25f * abs(osc(sp)); val path = Path()
        stroke(p, col("color"), s * 0.12f)
        for (side in DC_SIDES) {
            val x = e.x + side * g
            c.drawArc(RectF(x - s, e.y - s * 0.7f, x + s, e.y + s * 0.7f), 200f, 140f, false, p)
            for (k in 0..2) {
                val a = -PIF / 2f + side * (0.35f + k * 0.4f)
                val ox = x + cos(a) * s; val oy = e.y + sin(a) * s * 0.7f; val l = s * 0.55f * fl
                path.reset(); path.moveTo(ox, oy); path.quadTo(ox + cos(a) * l, oy + sin(a) * l, ox + cos(a + side * 0.6f) * l * 1.2f, oy + sin(a + side * 0.6f) * l * 1.2f)
                c.drawPath(path, p)
            }
        }
        true
    }
    decal(
        ModType.FACE_GEMS, "Face gems", "Little sparkling gems stuck under the eyes.",
        listOf(size("Gem size", 0.4f), gapParam(), speed("Glints", 0, 4, 1)), "Under the eyes",
        listOf(col("color", "Gems", 0xFF7FE3FF)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.47f); val g = dcGap(); val s = rad * (0.03f + p("size") * 0.07f); val path = Path(); val st = Path()
        for ((ix, side) in DC_SIDES.withIndex()) for (k in 0..2) {
            val gx = e.x + side * g + (k - 1) * s * 1.3f; val gy = e.y + abs(k - 1) * -s * 0.4f + s * 0.4f
            val r = s * (if (k == 1) 0.8f else 0.55f); val cc = fromHsv(fr(hsv(col("color"), FloatArray(3))[0] + k * 0.08f), 0.5f, 1f)
            dcShape(c, p, dcPoly(path, gx, gy - r, gx + r * 0.6f, gy, gx, gy + r, gx - r * 0.6f, gy), cc, r * 0.12f, -1)
            val gl = if (sp == 0) 0f else dcBump(fr(sp * t + ix * 0.3f + k * 0.15f), 0f, 0.2f)
            if (gl > 0f) { fill(p, fade(-1, gl)); star(st, gx + r * 0.3f, gy - r * 0.4f, r * 0.8f * gl, 4, 0.2f); c.drawPath(st, p) }
        }
        true
    }
    decal(
        ModType.NOSEBLEED, "Nosebleed", "The anime nosebleed: two red streams dripping from the nose.",
        listOf(size("Size", 0.4f), speed("Drips", 1, 4, 1), lineW(), lineSoft()), "Nose", listOf(col("color", "Blood", 0xFFE0102A)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.55f); val s = rad * (0.03f + p("size") * 0.06f); val q = fr(sp * t); val a = 1f - sm(0.9f, 1f, q)
        val path = Path()
        for (side in DC_SIDES) {
            val x = n0.x + side * s * 0.6f; val len = s * (1f + 2.5f * q)
            stroke(p, fade(col("color"), a), s * 0.45f); c.drawLine(x, n0.y, x + side * s * 0.15f, n0.y + len, p)
            dcDrop(path, x + side * s * 0.15f, n0.y + len + s * 0.3f, s * 0.35f); fill(p, fade(col("color"), a)); c.drawPath(path, p)
        }
        true
    }
    decal(
        ModType.BEARD, "Beard", "A full bushy beard and mustache around the mouth.",
        listOf(size("Beard size", 0.4f), speed("Wiggles", 0, 4, 0)), "Mouth", listOf(col("color", "Beard", 0xFF5A3A22)),
    ) { c, p ->
        val ch = anchorAt(0.5f, 0.72f); val w = bounds.width() * (0.22f + p("size") * 0.18f); val h = w * 0.85f; val x = ch.x; val y = ch.y
        val cc = col("color")
        dcTurned(c, dcWob(3f), x, y - h * 0.4f) {
            val outer = Path(); outer.addOval(RectF(x - w, y - h, x + w, y + h), Path.Direction.CW)
            val cut = Path(); cut.addRect(x - w - 1f, y - h - 1f, x + w + 1f, y - h * 0.45f, Path.Direction.CW)
            val face = Path(); face.addOval(RectF(x - w * 0.72f, y - h * 0.95f, x + w * 0.72f, y + h * 0.3f), Path.Direction.CW)
            outer.op(cut, Path.Op.DIFFERENCE); outer.op(face, Path.Op.DIFFERENCE)
            dcShape(c, p, outer, cc, w * 0.02f, dcInk(cc, 0.3f))
            val mu = Path(); mu.moveTo(x - w * 0.55f, y + h * 0.05f); mu.quadTo(x, y - h * 0.35f, x + w * 0.55f, y + h * 0.05f)
            mu.quadTo(x, y - h * 0.1f, x - w * 0.55f, y + h * 0.05f); mu.close()
            dcShape(c, p, mu, cc, w * 0.02f, dcInk(cc, 0.3f))
        }
        true
    }
    decal(
        ModType.BUCK_TEETH, "Buck teeth", "Two big goofy front teeth, chattering.",
        listOf(size("Teeth size", 0.4f), speed("Chatters", 0, 12, 4), lineW(), lineSoft()), "Mouth",
    ) { c, p ->
        val m0 = anchorAt(0.5f, 0.7f); val s = rad * (0.06f + p("size") * 0.14f); val bob = if (sp == 0) 0f else s * 0.08f * abs(osc(sp))
        for (side in DC_SIDES) {
            val l = if (side < 0f) m0.x - s * 0.42f else m0.x + s * 0.02f
            val r = RectF(l, m0.y, l + s * 0.4f, m0.y + s * 0.55f + bob)
            fill(p, -1); c.drawRoundRect(r, s * 0.08f, s * 0.08f, p)
            stroke(p, 0xFF8A8A92.toInt(), s * 0.05f); c.drawRoundRect(r, s * 0.08f, s * 0.08f, p)
        }
        true
    }
    decal(
        ModType.SHOCK_MOUTH, "Shocked mouth", "A gaping O mouth stretching in shock.",
        listOf(size("Mouth size", 0.4f), speed("Gasps", 0, 8, 2), lineW(), lineSoft()), "Mouth",
        listOf(col("color", "Mouth", 0xFF3A0A12), col("tongue", "Tongue", 0xFFFF6F91)),
    ) { c, p ->
        val m0 = anchorAt(0.5f, 0.72f); val s = rad * (0.08f + p("size") * 0.16f)
        val sy = if (sp == 0) 1f else 0.85f + 0.25f * pulse()
        val r = RectF(m0.x - s * 0.4f, m0.y - s * 0.55f * sy, m0.x + s * 0.4f, m0.y + s * 0.55f * sy)
        fill(p, col("color")); c.drawOval(r, p)
        dcInOval(c, r) { fill(p, col("tongue")); c.drawOval(m0.x - s * 0.35f, r.bottom - s * 0.35f, m0.x + s * 0.35f, r.bottom + s * 0.2f, p) }
        stroke(p, dcInk(col("color"), 0.5f), s * 0.07f); c.drawOval(r, p)
        true
    }
    decal(
        ModType.CAT_MOUTH, "Cat mouth", "A smug little :3 cat mouth.",
        listOf(size("Mouth size", 0.4f), speed("Wiggles", 0, 8, 0), lineW(), lineSoft()), "Mouth", listOf(col("color", "Ink", 0xFF1A1A1A)),
    ) { c, p ->
        val m0 = anchorAt(0.5f, 0.7f); val s = rad * (0.06f + p("size") * 0.14f)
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
        ModType.PIRATE_HAT, "Pirate hat", "A black tricorn pirate hat with gold trim and a skull. Arr!",
        hatParams(tilt = -6f) + listOf(lineW(), lineSoft()), "Head top", listOf(col("color", "Hat", 0xFF1E1E24), col("trim", "Trim", 0xFFFFC21A)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.25f + p("size") * 0.45f); val x = hd.x; val y = hd.y
        dcTurned(c, p("tilt") + dcWob(4f), x, y) {
            val path = Path(); path.moveTo(x - s, y); path.quadTo(x - s * 0.9f, y - s * 0.7f, x - s * 0.5f, y - s * 0.55f)
            path.quadTo(x, y - s * 1.0f, x + s * 0.5f, y - s * 0.55f); path.quadTo(x + s * 0.9f, y - s * 0.7f, x + s, y)
            path.quadTo(x, y - s * 0.25f, x - s, y); path.close()
            dcShape(c, p, path, col("color"), s * 0.05f, col("trim"))
            fill(p, -1); c.drawCircle(x, y - s * 0.5f, s * 0.13f, p); c.drawRect(x - s * 0.07f, y - s * 0.42f, x + s * 0.07f, y - s * 0.33f, p)
            stroke(p, -1, s * 0.04f); c.drawLine(x - s * 0.2f, y - s * 0.38f, x + s * 0.2f, y - s * 0.25f, p); c.drawLine(x + s * 0.2f, y - s * 0.38f, x - s * 0.2f, y - s * 0.25f, p)
            fill(p, col("color")); c.drawCircle(x - s * 0.05f, y - s * 0.52f, s * 0.035f, p); c.drawCircle(x + s * 0.05f, y - s * 0.52f, s * 0.035f, p)
        }
        true
    }
    decal(
        ModType.VIKING_HELMET, "Viking helmet", "A round metal helmet with two big horns.",
        hatParams(label = "Helmet size"), "Head top",
        listOf(col("color", "Helmet", 0xFF9AA3AE), col("horns", "Horns", 0xFFF2E8D0)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.1f); val s = rad * (0.22f + p("size") * 0.45f); val x = hd.x; val y = hd.y
        dcTurned(c, p("tilt") + dcWob(4f), x, y) {
            val path = Path()
            for (side in DC_SIDES) {
                path.reset(); path.moveTo(x + side * s * 0.5f, y - s * 0.2f)
                path.quadTo(x + side * s * 1.0f, y - s * 0.3f, x + side * s * 1.05f, y - s * 0.95f)
                path.quadTo(x + side * s * 0.8f, y - s * 0.45f, x + side * s * 0.45f, y - s * 0.45f); path.close()
                dcShape(c, p, path, col("horns"), s * 0.03f)
            }
            fill(p, col("color")); c.drawArc(RectF(x - s * 0.6f, y - s * 0.65f, x + s * 0.6f, y + s * 0.55f), 180f, 180f, true, p)
            fill(p, dcInk(col("color"), 0.25f)); c.drawRect(x - s * 0.62f, y - s * 0.12f, x + s * 0.62f, y + s * 0.04f, p)
            c.drawRect(x - s * 0.06f, y - s * 0.65f, x + s * 0.06f, y - s * 0.1f, p)
            fill(p, mix(col("color"), -1, 0.4f)); for (k in -2..2) c.drawCircle(x + k * s * 0.25f, y - s * 0.04f, s * 0.03f, p)
        }
        true
    }
    decal(
        ModType.TIARA, "Tiara", "A sparkling silver tiara with gems.",
        listOf(size("Tiara size", 0.4f), speed("Sparkles", 0, 6, 2)), "Head top",
        listOf(col("color", "Silver", 0xFFDDE3EA), col("gem", "Gem", 0xFFFF4FA0)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.06f); val s = rad * (0.2f + p("size") * 0.4f); val x = hd.x; val y = hd.y
        val path = Path(); path.moveTo(x - s, y)
        for (k in 0..8) { val q = k / 8f; val px = x - s + 2f * s * q; val hh = if (k % 2 == 0) s * (0.25f + 0.35f * (1f - abs(q - 0.5f) * 2f)) else s * 0.12f; path.lineTo(px, y - hh) }
        path.lineTo(x + s, y); path.quadTo(x, y - s * 0.1f, x - s, y); path.close()
        dcShape(c, p, path, col("color"), s * 0.03f, 0xFF7A808C.toInt())
        val gm = Path(); dcShape(c, p, dcPoly(gm, x, y - s * 0.55f, x + s * 0.1f, y - s * 0.4f, x, y - s * 0.25f, x - s * 0.1f, y - s * 0.4f), col("gem"), s * 0.02f, -1)
        if (sp != 0) {
            val st = Path()
            for (k in 0..2) {
                val gl = dcBump(fr(sp * t + k / 3f), 0f, 0.25f)
                if (gl > 0f) { fill(p, fade(-1, gl)); star(st, x + (k - 1) * s * 0.55f, y - s * (0.45f - abs(k - 1) * 0.15f), s * 0.15f * gl, 4, 0.2f); c.drawPath(st, p) }
            }
        }
        true
    }
    decal(
        ModType.HAIR_BOW, "Hair bow", "A big cute bow on the side of the head, bouncing.",
        listOf(size("Bow size", 0.4f), ang("tilt", "Tilt", -15f), speed("Bounces", 0, 8, 2)), "Where it sits",
        listOf(col("color", "Bow", 0xFFFF5C9A)),
    ) { c, p ->
        val an = anchorAt(0.72f, 0.06f); val s = rad * (0.12f + p("size") * 0.25f); val x = an.x; val y = an.y; val cc = col("color")
        val sc = if (sp == 0) 1f else 1f + 0.08f * abs(osc(sp))
        dcTurned(c, p("tilt"), x, y) {
            dcScaled(c, sc, 2f - sc, x, y) {
                val path = Path()
                for (side in DC_SIDES) {
                    path.reset(); path.moveTo(x, y); path.lineTo(x + side * s * 0.4f, y + s * 0.9f); path.lineTo(x + side * s * 0.15f, y + s * 0.8f); path.close()
                    dcShape(c, p, path, dcInk(cc, 0.15f), s * 0.04f)
                    path.reset(); path.moveTo(x, y)
                    path.cubicTo(x + side * s * 0.6f, y - s * 0.7f, x + side * s * 1.1f, y - s * 0.3f, x + side * s * 1.0f, y)
                    path.cubicTo(x + side * s * 1.1f, y + s * 0.3f, x + side * s * 0.6f, y + s * 0.7f, x, y); path.close()
                    dcShape(c, p, path, cc, s * 0.05f)
                }
                dcBall(c, p, x, y, s * 0.2f, cc)
            }
        }
        true
    }
    decal(
        ModType.JESTER_HAT, "Jester hat", "A three-pointed jester hat with jingling bells.",
        hatParams(), "Head top",
        listOf(col("a", "Color 1", 0xFFE53935), col("b", "Color 2", 0xFF3949AB), col("bell", "Bells", 0xFFFFC21A)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.06f); val s = rad * (0.22f + p("size") * 0.45f); val x = hd.x; val y = hd.y
        dcTurned(c, p("tilt"), x, y) {
            val path = Path()
            for (k in -1..1) {
                val bl = x - s * 0.6f + (k + 1) * s * 0.4f; val br = bl + s * 0.4f
                val tx = x + k * s * 0.95f + dcWob(s * 0.1f, sp, k * 0.2f); val ty = y - s * (1.0f - 0.3f * abs(k)) + (if (k != 0) s * 0.3f else 0f)
                path.reset(); path.moveTo(bl, y - s * 0.1f); path.quadTo((bl + tx) / 2f - s * 0.1f, ty + s * 0.2f, tx, ty)
                path.quadTo((br + tx) / 2f + s * 0.1f, ty + s * 0.4f, br, y - s * 0.1f); path.close()
                dcShape(c, p, path, if (k == 0) col("b") else col("a"), s * 0.03f)
                dcBall(c, p, tx, ty, s * 0.09f, col("bell"))
            }
            fill(p, col("bell")); c.drawRoundRect(x - s * 0.65f, y - s * 0.18f, x + s * 0.65f, y + s * 0.02f, s * 0.08f, s * 0.08f, p)
        }
        true
    }
    decal(
        ModType.BERET, "Beret", "A soft tilted beret with a little stem. Très chic.",
        hatParams(tilt = -14f) + listOf(lineW(), lineSoft()), "Head top", listOf(col("color", "Beret", 0xFFB3122E)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.08f); val s = rad * (0.22f + p("size") * 0.45f); val x = hd.x; val y = hd.y; val cc = col("color")
        dcTurned(c, p("tilt") + dcWob(3f), x, y) {
            val path = Path(); path.addOval(RectF(x - s * 0.8f, y - s * 0.55f, x + s * 0.7f, y + s * 0.05f), Path.Direction.CW)
            dcShape(c, p, path, cc, s * 0.03f)
            fill(p, mix(cc, -1, 0.15f)); c.drawOval(x - s * 0.6f, y - s * 0.5f, x + s * 0.2f, y - s * 0.3f, p)
            stroke(p, dcInk(cc), s * 0.06f); c.drawLine(x - s * 0.05f, y - s * 0.55f, x + s * 0.02f, y - s * 0.7f, p)
        }
        true
    }
    decal(
        ModType.FEZ, "Fez", "A little red fez with a swinging black tassel.",
        hatParams(tilt = 8f) + listOf(lineW(), lineSoft()), "Head top", listOf(col("color", "Fez", 0xFFC62828), col("tassel", "Tassel", 0xFF1A1A1A)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.18f + p("size") * 0.35f); val x = hd.x; val y = hd.y; val cc = col("color")
        dcTurned(c, p("tilt"), x, y) {
            val path = Path(); dcPoly(path, x - s * 0.45f, y, x - s * 0.33f, y - s * 0.75f, x + s * 0.33f, y - s * 0.75f, x + s * 0.45f, y)
            dcShape(c, p, path, cc, s * 0.03f)
            fill(p, dcInk(cc, 0.2f)); c.drawOval(x - s * 0.33f, y - s * 0.82f, x + s * 0.33f, y - s * 0.68f, p)
            val sw = 0.3f + (if (sp == 0) 0f else 0.35f * osc(sp))
            val ex = x + s * 0.3f + s * 0.4f * sin(sw); val ey = y - s * 0.75f + s * 0.45f * cos(sw)
            stroke(p, col("tassel"), s * 0.04f); c.drawLine(x, y - s * 0.78f, x + s * 0.3f, y - s * 0.75f, p); c.drawLine(x + s * 0.3f, y - s * 0.75f, ex, ey, p)
            fill(p, col("tassel")); c.drawCircle(ex, ey, s * 0.06f, p)
        }
        true
    }
    decal(
        ModType.STRAW_HAT, "Straw hat", "A wide summer straw hat with a red band.",
        hatParams(tilt = 5f) + listOf(lineW(), lineSoft()), "Head top", listOf(col("color", "Straw", 0xFFF2C66B), col("band", "Band", 0xFFD7263D)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.07f); val s = rad * (0.25f + p("size") * 0.5f); val x = hd.x; val y = hd.y; val cc = col("color")
        dcTurned(c, p("tilt") + dcWob(4f), x, y) {
            val brim = Path(); brim.addOval(RectF(x - s * 1.05f, y - s * 0.25f, x + s * 1.05f, y + s * 0.12f), Path.Direction.CW)
            dcShape(c, p, brim, cc, s * 0.03f)
            val crown = Path(); crown.addArc(RectF(x - s * 0.5f, y - s * 0.75f, x + s * 0.5f, y + s * 0.2f), 180f, 180f); crown.close()
            dcShape(c, p, crown, cc, s * 0.03f)
            fill(p, col("band")); c.drawRect(x - s * 0.5f, y - s * 0.22f, x + s * 0.5f, y - s * 0.08f, p)
            stroke(p, dcInk(cc, 0.2f), s * 0.015f)
            for (k in 1..3) c.drawArc(RectF(x - s * 0.5f, y - s * 0.75f + k * s * 0.1f, x + s * 0.5f, y + s * 0.2f), 200f, 140f, false, p)
        }
        true
    }
    decal(
        ModType.HARD_HAT, "Hard hat", "A yellow construction hard hat. Safety first!",
        hatParams() + listOf(lineW(), lineSoft()), "Head top", listOf(col("color", "Hat", 0xFFFFC400)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.07f); val s = rad * (0.22f + p("size") * 0.45f); val x = hd.x; val y = hd.y; val cc = col("color")
        dcTurned(c, p("tilt") + dcWob(3f), x, y) {
            val dome = Path(); dome.addArc(RectF(x - s * 0.6f, y - s * 0.75f, x + s * 0.6f, y + s * 0.45f), 180f, 180f); dome.close()
            dcShape(c, p, dome, cc, s * 0.03f)
            fill(p, dcInk(cc, 0.12f)); c.drawRoundRect(x - s * 0.12f, y - s * 0.72f, x + s * 0.12f, y - s * 0.05f, s * 0.06f, s * 0.06f, p)
            fill(p, cc); c.drawRoundRect(x - s * 0.8f, y - s * 0.12f, x + s * 0.8f, y + s * 0.04f, s * 0.08f, s * 0.08f, p)
            stroke(p, dcInk(cc), s * 0.03f); c.drawRoundRect(x - s * 0.8f, y - s * 0.12f, x + s * 0.8f, y + s * 0.04f, s * 0.08f, s * 0.08f, p)
            fill(p, 0x55FFFFFF); c.drawOval(x - s * 0.45f, y - s * 0.6f, x - s * 0.25f, y - s * 0.3f, p)
        }
        true
    }
    decal(
        ModType.NINJA_HEADBAND, "Ninja headband", "A headband across the forehead with its tails fluttering.",
        listOf(size("Band width", 0.4f), speed("Flutters", 0, 8, 3), lineW(), lineSoft()), "Forehead",
        listOf(col("color", "Band", 0xFF1F3A93), col("plate", "Plate", 0xFFC9CDD6)),
    ) { c, p ->
        val fh = anchorAt(0.5f, 0.22f); val wd = bounds.width() * 0.42f; val bh = rad * (0.06f + p("size") * 0.08f); val cc = col("color")
        val path = Path(); path.moveTo(fh.x - wd, fh.y); path.quadTo(fh.x, fh.y - bh * 0.8f, fh.x + wd, fh.y)
        path.lineTo(fh.x + wd, fh.y + bh); path.quadTo(fh.x, fh.y + bh * 0.2f, fh.x - wd, fh.y + bh); path.close()
        dcShape(c, p, path, cc, bh * 0.08f)
        fill(p, col("plate")); c.drawRoundRect(fh.x - bh * 1.3f, fh.y - bh * 0.25f, fh.x + bh * 1.3f, fh.y + bh * 0.75f, bh * 0.15f, bh * 0.15f, p)
        stroke(p, dcInk(col("plate"), 0.4f), bh * 0.08f); c.drawLine(fh.x - bh * 0.6f, fh.y + bh * 0.25f, fh.x + bh * 0.6f, fh.y + bh * 0.25f, p)
        for (k in 0..1) {
            val tail = Path(); val x0 = fh.x + wd; val y0 = fh.y + bh * 0.5f
            tail.moveTo(x0, y0 - bh * 0.4f)
            for (j in 1..8) { val q = j / 8f; tail.lineTo(x0 + q * wd * 0.8f, y0 + q * bh * (2f + k * 1.5f) + bh * 0.6f * sin(TAU * (q * 1.5f - sp * t) + k)) }
            for (j in 8 downTo 0) { val q = j / 8f; tail.lineTo(x0 + q * wd * 0.8f, y0 + bh * 0.5f + q * bh * (2f + k * 1.5f) + bh * 0.6f * sin(TAU * (q * 1.5f - sp * t) + k)) }
            tail.close(); dcShape(c, p, tail, cc, bh * 0.06f)
        }
        true
    }
    decal(
        ModType.SPACE_HELMET, "Space helmet", "A round glass astronaut helmet with a collar ring.",
        listOf(size("Helmet size", 0.5f), speed("Glints", 0, 4, 1), lineW(), lineSoft()), "Head", listOf(col("color", "Collar", 0xFFE6E9EE)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.38f); val r = rad * (0.45f + p("size") * 0.5f)
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(hd.x, hd.y, r, intArrayOf(0x10BFE6FF, 0x40BFE6FF, 0x80BFE6FF.toInt()), floatArrayOf(0f, 0.8f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(hd.x, hd.y, r, p); p.shader = null
        stroke(p, 0xAAFFFFFF.toInt(), r * 0.03f); c.drawCircle(hd.x, hd.y, r, p)
        stroke(p, 0xCCFFFFFF.toInt(), r * 0.06f); c.drawArc(RectF(hd.x - r * 0.8f, hd.y - r * 0.8f, hd.x + r * 0.8f, hd.y + r * 0.8f), 200f, 50f, false, p)
        val cl0 = col("color")
        fill(p, cl0); c.drawRoundRect(hd.x - r * 0.75f, hd.y + r * 0.78f, hd.x + r * 0.75f, hd.y + r * 1.05f, r * 0.1f, r * 0.1f, p)
        stroke(p, dcInk(cl0, 0.3f), r * 0.02f); c.drawRoundRect(hd.x - r * 0.75f, hd.y + r * 0.78f, hd.x + r * 0.75f, hd.y + r * 1.05f, r * 0.1f, r * 0.1f, p)
        if (sp != 0) {
            val gl = dcBump(fr(sp * t), 0f, 0.3f)
            if (gl > 0f) { fill(p, fade(-1, gl)); val st = Path(); star(st, hd.x + r * 0.5f, hd.y - r * 0.55f, r * 0.15f * gl, 4, 0.2f); c.drawPath(st, p) }
        }
        true
    }
    decal(
        ModType.FOX_EARS, "Fox ears", "Tall orange fox ears with fluffy white insides, twitching.",
        listOf(size("Ear size", 0.4f), gapParam(0.5f, "Ear distance"), speed("Twitches", 0, 6, 2)), "Head top",
        listOf(col("fur", "Fur", 0xFFF07A1E), col("inner", "Inside", 0xFFFFF4E8)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.15f + p("size") * 0.3f); val g = bounds.width() * (0.12f + p("gap") * 0.25f)
        val path = Path()
        for ((ix, side) in DC_SIDES.withIndex()) {
            val bx = hd.x + side * g; val tw = if (sp == 0) 0f else 12f * dcBump(fr(sp * t + ix * 0.4f), 0f, 0.12f)
            dcTurned(c, side * (8f + tw), bx, hd.y) {
                dcShape(c, p, dcPoly(path, bx - s * 0.5f, hd.y + s * 0.15f, bx + side * s * 0.1f, hd.y - s * 1.3f, bx + s * 0.5f, hd.y + s * 0.15f), col("fur"), s * 0.05f)
                fill(p, col("inner")); c.drawPath(dcPoly(path, bx - s * 0.25f, hd.y + s * 0.05f, bx + side * s * 0.06f, hd.y - s * 0.85f, bx + s * 0.25f, hd.y + s * 0.05f), p)
                fill(p, 0xFF2A1A10.toInt()); c.drawPath(dcPoly(path, bx + side * s * 0.1f, hd.y - s * 1.3f, bx + side * s * 0.1f - s * 0.12f, hd.y - s * 1.0f, bx + side * s * 0.1f + s * 0.12f, hd.y - s * 1.0f), p)
            }
        }
        true
    }
    decal(
        ModType.DINO_SPIKES, "Dino spikes", "A row of dinosaur spikes along the top of the head.",
        listOf(size("Spike size", 0.4f), n("count", "Spikes", 3, 9, 5, TrackHint.PLAIN), speed("Wiggles", 0, 8, 1)), "Head top",
        listOf(col("color", "Spikes", 0xFF5BC236)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.06f); val ns = i("count"); val wd = bounds.width() * 0.35f; val s = rad * (0.08f + p("size") * 0.18f)
        val path = Path()
        for (k in 0 until ns) {
            val q = (k + 0.5f) / ns; val x = hd.x - wd + 2f * wd * q; val y = hd.y + 4f * (q - 0.5f) * (q - 0.5f) * s * 1.5f
            val hh = s * (1.2f - 0.6f * abs(q - 0.5f) * 2f) * (1f + (if (sp == 0) 0f else 0.1f * osc(sp, q)))
            val bw = wd / ns
            dcShape(c, p, dcPoly(path, x - bw, y + s * 0.1f, x + bw * 0.2f, y - hh, x + bw, y + s * 0.1f), col("color"), s * 0.06f)
        }
        true
    }
    decal(
        ModType.HEAD_SPROUT, "Head sprout", "A little sprout growing out of the head, swaying.",
        listOf(size("Sprout size", 0.4f), speed("Sways", 0, 6, 2), lineW(), lineSoft()), "Head top", listOf(col("color", "Leaves", 0xFF5DBB63)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.03f); val s = rad * (0.12f + p("size") * 0.25f); val cc = col("color")
        dcTurned(c, dcWob(12f), hd.x, hd.y) {
            val tx = hd.x; val ty = hd.y - s
            stroke(p, dcInk(cc, 0.2f), s * 0.08f); val st = Path(); st.moveTo(hd.x, hd.y); st.quadTo(hd.x + s * 0.15f, hd.y - s * 0.5f, tx, ty); c.drawPath(st, p)
            val path = Path()
            for (side in DC_SIDES) {
                path.reset(); path.moveTo(tx, ty); path.quadTo(tx + side * s * 0.4f, ty - s * 0.5f, tx + side * s * 0.9f, ty - s * 0.2f)
                path.quadTo(tx + side * s * 0.4f, ty + s * 0.15f, tx, ty); path.close()
                dcShape(c, p, path, cc, s * 0.04f)
                stroke(p, dcInk(cc, 0.3f), s * 0.03f); c.drawLine(tx, ty, tx + side * s * 0.7f, ty - s * 0.18f, p)
            }
        }
        true
    }
    decal(
        ModType.ELF_EARS, "Elf ears", "Long pointy elf ears on the sides of the head, wiggling.",
        listOf(size("Ear size", 0.4f), gapParam(0.6f, "Ear distance"), speed("Wiggles", 0, 6, 1), lineW(), lineSoft()), "Head",
        listOf(col("color", "Skin", 0xFFF2C4A0)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.4f); val s = rad * (0.12f + p("size") * 0.25f); val g = bounds.width() * (0.25f + p("gap") * 0.2f); val cc = col("color")
        val path = Path()
        for ((ix, side) in DC_SIDES.withIndex()) {
            val x = hd.x + side * g
            dcTurned(c, side * dcWob(8f, sp, ix * 0.5f), x, hd.y) {
                path.reset(); path.moveTo(x, hd.y - s * 0.3f); path.quadTo(x + side * s * 0.6f, hd.y - s * 0.5f, x + side * s * 1.3f, hd.y - s * 0.9f)
                path.quadTo(x + side * s * 0.8f, hd.y + s * 0.1f, x, hd.y + s * 0.4f); path.close()
                dcShape(c, p, path, cc, s * 0.05f, dcInk(cc, 0.3f))
                stroke(p, dcInk(cc, 0.15f), s * 0.05f); c.drawLine(x + side * s * 0.15f, hd.y, x + side * s * 0.8f, hd.y - s * 0.5f, p)
            }
        }
        true
    }
}

// ---- accessories ---------------------------------------------------------------------------------

private fun GenReg.wearDecals3() {
    decal(
        ModType.ROUND_GLASSES, "Round glasses", "Thin round golden glasses with a glint.",
        listOf(size("Lens size", 0.4f), gapParam(), speed("Glints", 0, 4, 1), lineW(), lineSoft()), "Between the eyes", listOf(col("color", "Frames", 0xFFC9A13A)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.08f + p("size") * 0.18f); val cc = col("color")
        for (side in DC_SIDES) {
            val x = e.x + side * g
            fill(p, 0x22CDEBFF); c.drawCircle(x, e.y, s, p)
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
        ModType.STAR_GLASSES, "Star glasses", "Party glasses with big star-shaped lenses, pulsing.",
        listOf(size("Lens size", 0.4f), gapParam(), speed("Pulses", 0, 8, 2), lineW(), lineSoft()), "Between the eyes",
        listOf(col("color", "Frames", 0xFFFF3DCB), col("lens", "Lenses", 0xFF7A2BFF)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.09f + p("size") * 0.2f) * (if (sp == 0) 1f else 1f + 0.08f * pulse())
        val path = Path()
        stroke(p, col("color"), s * 0.15f); c.drawLine(e.x - g + s * 0.6f, e.y - s * 0.2f, e.x + g - s * 0.6f, e.y - s * 0.2f, p)
        for (side in DC_SIDES) {
            star(path, e.x + side * g, e.y, s, 5, 0.55f)
            fill(p, fade(col("lens"), 0.75f)); c.drawPath(path, p)
            stroke(p, col("color"), s * 0.14f); c.drawPath(path, p)
        }
        true
    }
    decal(
        ModType.SKI_GOGGLES, "Ski goggles", "Wide mirrored ski goggles with a strap and a shine sliding over.",
        listOf(size("Goggle size", 0.5f), speed("Shines", 0, 4, 1), lineW(), lineSoft()), "Between the eyes",
        listOf(col("a", "Mirror", 0xFFFF7A1A), col("b", "Mirror 2", 0xFF7A2BFF), col("strap", "Strap", 0xFF202028)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val wd = bounds.width() * (0.25f + p("size") * 0.2f); val hh = wd * 0.42f
        fill(p, col("strap")); c.drawRect(bounds.left + bounds.width() * 0.05f, e.y - hh * 0.25f, bounds.right - bounds.width() * 0.05f, e.y + hh * 0.25f, p)
        val r = RectF(e.x - wd, e.y - hh / 2f, e.x + wd, e.y + hh / 2f)
        fill(p, 0xFF2A2A30.toInt()); c.drawRoundRect(RectF(r.left - hh * 0.12f, r.top - hh * 0.12f, r.right + hh * 0.12f, r.bottom + hh * 0.12f), hh * 0.5f, hh * 0.5f, p)
        p.reset(); p.isAntiAlias = true
        p.shader = LinearGradient(0f, r.top, 0f, r.bottom, col("a"), col("b"), Shader.TileMode.CLAMP)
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
        ModType.HERO_MASK, "Hero mask", "A superhero eye mask with cut-out eyes.",
        listOf(size("Mask size", 0.5f), gapParam(), speed("Flutters", 0, 6, 0), lineW(), lineSoft()), "Between the eyes", listOf(col("color", "Mask", 0xFF1A1A1A)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.1f + p("size") * 0.15f); val cc = col("color")
        val mask = Path(); mask.moveTo(e.x - g - s * 1.6f, e.y - s * 0.3f)
        mask.quadTo(e.x - g, e.y - s * 1.3f, e.x, e.y - s * 0.5f); mask.quadTo(e.x + g, e.y - s * 1.3f, e.x + g + s * 1.6f, e.y - s * 0.3f)
        mask.quadTo(e.x + g + s * 0.8f, e.y + s * 1.2f, e.x, e.y + s * 0.4f); mask.quadTo(e.x - g - s * 0.8f, e.y + s * 1.2f, e.x - g - s * 1.6f, e.y - s * 0.3f); mask.close()
        for (side in DC_SIDES) { val h0 = Path(); h0.addOval(RectF(e.x + side * g - s * 0.6f, e.y - s * 0.4f, e.x + side * g + s * 0.6f, e.y + s * 0.35f), Path.Direction.CW); mask.op(h0, Path.Op.DIFFERENCE) }
        dcShape(c, p, mask, cc, s * 0.06f, mix(cc, -1, 0.25f))
        for (side in DC_SIDES) {
            val tx = e.x + side * (g + s * 1.6f); val w0 = dcWob(s * 0.25f, sp, if (side < 0f) 0f else 0.3f)
            stroke(p, cc, s * 0.2f); c.drawLine(tx, e.y - s * 0.2f, tx + side * s * 0.8f, e.y + s * 0.5f + w0, p)
        }
        true
    }
    decal(
        ModType.VR_HEADSET, "VR headset", "A chunky VR headset over the eyes with glowing lights.",
        listOf(size("Headset size", 0.5f), speed("Blinks", 0, 8, 2), lineW(), lineSoft()), "Between the eyes",
        listOf(col("color", "Headset", 0xFFF4F4F8), col("glow", "Lights", 0xFF22D3EE)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val wd = bounds.width() * (0.25f + p("size") * 0.2f); val hh = wd * 0.5f; val cc = col("color")
        fill(p, 0xFF2A2A30.toInt()); c.drawRect(bounds.left + bounds.width() * 0.08f, e.y - hh * 0.15f, bounds.right - bounds.width() * 0.08f, e.y + hh * 0.15f, p)
        val r = RectF(e.x - wd, e.y - hh / 2f, e.x + wd, e.y + hh / 2f)
        fill(p, cc); c.drawRoundRect(r, hh * 0.3f, hh * 0.3f, p)
        stroke(p, dcInk(cc, 0.35f), hh * 0.04f); c.drawRoundRect(r, hh * 0.3f, hh * 0.3f, p)
        fill(p, 0xFF1A1A22.toInt()); c.drawRoundRect(r.left + hh * 0.15f, r.top + hh * 0.15f, r.right - hh * 0.15f, r.bottom - hh * 0.15f, hh * 0.2f, hh * 0.2f, p)
        for (k in 0..2) {
            val on = if (sp == 0) 1f else 0.4f + 0.6f * dcBump(fr(sp * t + k / 3f), 0f, 0.5f)
            fill(p, fade(col("glow"), on)); c.drawCircle(e.x + (k - 1) * hh * 0.4f, e.y, hh * 0.08f, p)
        }
        true
    }
    decal(
        ModType.PEARL_NECKLACE, "Pearl necklace", "A string of shiny pearls around the neck.",
        listOf(size("Necklace size", 0.5f), n("count", "Pearls", 7, 21, 13, TrackHint.PLAIN)), "Neck", listOf(col("color", "Pearls", 0xFFF6F1EA)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.88f); val wd = bounds.width() * (0.15f + p("size") * 0.2f); val np = i("count"); val r = wd * 1.4f / np
        for (k in 0 until np) {
            val q = k / (np - 1f); val x = n0.x - wd + 2f * wd * q; val y = n0.y - wd * 0.25f + 4f * q * (1f - q) * wd * 0.45f
            dcBall(c, p, x, y, r * (0.85f + 0.15f * (1f - abs(q - 0.5f) * 2f)), col("color"))
        }
        true
    }
    decal(
        ModType.SCARF, "Scarf", "A striped knitted scarf around the neck, its end swaying.",
        listOf(size("Scarf size", 0.5f), speed("Sways", 0, 6, 1), lineW(), lineSoft()), "Neck",
        listOf(col("a", "Scarf", 0xFFD7263D), col("b", "Stripes", 0xFFF4F4F4)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.88f); val wd = bounds.width() * (0.2f + p("size") * 0.2f); val hh = wd * 0.3f
        val band = Path(); band.moveTo(n0.x - wd, n0.y - hh * 0.5f); band.quadTo(n0.x, n0.y + hh * 0.3f, n0.x + wd, n0.y - hh * 0.5f)
        band.lineTo(n0.x + wd, n0.y + hh * 0.5f); band.quadTo(n0.x, n0.y + hh * 1.3f, n0.x - wd, n0.y + hh * 0.5f); band.close()
        dcShape(c, p, band, col("a"), hh * 0.05f)
        val ex = n0.x + wd * 0.45f; val sw = dcWob(10f)
        dcTurned(c, sw, ex, n0.y + hh * 0.5f) {
            val r = RectF(ex - hh * 0.45f, n0.y + hh * 0.5f, ex + hh * 0.45f, n0.y + hh * 3.2f)
            fill(p, col("a")); c.drawRect(r, p)
            fill(p, col("b")); for (k in 0..2) c.drawRect(r.left, r.top + hh * (0.6f + k * 0.7f), r.right, r.top + hh * (0.85f + k * 0.7f), p)
            stroke(p, col("a"), hh * 0.08f); for (k in 0..4) { val fx = r.left + r.width() * k / 4f; c.drawLine(fx, r.bottom, fx, r.bottom + hh * 0.35f, p) }
        }
        true
    }
    decal(
        ModType.NECKTIE, "Necktie", "A striped necktie under the chin, flapping.",
        listOf(size("Tie size", 0.4f), speed("Flaps", 0, 8, 1), lineW(), lineSoft()), "Neck",
        listOf(col("color", "Tie", 0xFF1F3A93), col("stripe", "Stripes", 0xFFFFC21A)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.9f); val s = rad * (0.15f + p("size") * 0.3f); val cc = col("color")
        dcTurned(c, dcWob(8f), n0.x, n0.y) {
            val path = Path(); dcPoly(path, n0.x - s * 0.15f, n0.y + s * 0.2f, n0.x + s * 0.15f, n0.y + s * 0.2f, n0.x + s * 0.28f, n0.y + s * 1.3f, n0.x, n0.y + s * 1.55f, n0.x - s * 0.28f, n0.y + s * 1.3f)
            fill(p, cc); c.drawPath(path, p)
            c.save(); c.clipPath(path); stroke(p, col("stripe"), s * 0.06f)
            for (k in 0..6) c.drawLine(n0.x - s * 0.4f, n0.y + s * (0.2f + k * 0.25f), n0.x + s * 0.4f, n0.y + s * (0.45f + k * 0.25f), p)
            c.restore()
            stroke(p, dcInk(cc), s * 0.03f); c.drawPath(path, p)
            dcShape(c, p, dcPoly(Path(), n0.x - s * 0.2f, n0.y - s * 0.05f, n0.x + s * 0.2f, n0.y - s * 0.05f, n0.x + s * 0.13f, n0.y + s * 0.22f, n0.x - s * 0.13f, n0.y + s * 0.22f), dcInk(cc, 0.1f), s * 0.03f)
        }
        true
    }
    decal(
        ModType.NECK_BANDANA, "Neck bandana", "A dotted bandana tied around the neck.",
        listOf(size("Bandana size", 0.4f), speed("Flutters", 0, 6, 0), lineW(), lineSoft()), "Neck",
        listOf(col("color", "Bandana", 0xFFD62828), col("dots", "Dots", 0xFFFFFFFF)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.86f); val s = rad * (0.2f + p("size") * 0.4f); val cc = col("color")
        dcTurned(c, dcWob(5f), n0.x, n0.y) {
            val path = Path(); path.moveTo(n0.x - s, n0.y); path.quadTo(n0.x, n0.y + s * 0.2f, n0.x + s, n0.y); path.lineTo(n0.x, n0.y + s * 0.9f); path.close()
            fill(p, cc); c.drawPath(path, p)
            c.save(); c.clipPath(path); fill(p, col("dots"))
            for (k in 0 until 12) c.drawCircle(n0.x + (hash(k, 1) - 0.5f) * s * 1.6f, n0.y + hash(k, 2) * s * 0.8f, s * 0.05f, p)
            c.restore()
            stroke(p, dcInk(cc), s * 0.03f); c.drawPath(path, p)
        }
        true
    }
    decal(
        ModType.HOOP_EARRINGS, "Hoop earrings", "Big golden hoop earrings swinging on both sides.",
        listOf(size("Hoop size", 0.4f), gapParam(0.6f, "Ear distance"), speed("Swings", 0, 6, 2), lineW(), lineSoft()), "Ears", listOf(col("color", "Gold", 0xFFFFC21A)),
    ) { c, p ->
        val ea = anchorAt(0.5f, 0.55f); val g = bounds.width() * (0.25f + p("gap") * 0.2f); val r = rad * (0.06f + p("size") * 0.14f)
        for ((ix, side) in DC_SIDES.withIndex()) {
            val x = ea.x + side * g
            dcTurned(c, dcWob(12f, sp, ix * 0.5f), x, ea.y) {
                stroke(p, dcInk(col("color"), 0.3f), r * 0.2f); c.drawCircle(x, ea.y + r, r, p)
                stroke(p, col("color"), r * 0.13f); c.drawCircle(x, ea.y + r, r, p)
            }
        }
        true
    }
    decal(
        ModType.LOLLIPOP, "Lollipop", "A swirly lollipop held in the mouth, its swirl turning.",
        listOf(size("Lollipop size", 0.4f), speed("Turns", 0, 4, 1), lineW(), lineSoft()), "Mouth",
        listOf(col("a", "Candy", 0xFFFF4FA0), col("b", "Swirl", 0xFFFFFFFF)),
    ) { c, p ->
        val m0 = anchorAt(0.55f, 0.72f); val s = rad * (0.1f + p("size") * 0.2f)
        val cx = m0.x + s * 1.1f; val cy = m0.y - s * 0.4f
        stroke(p, 0xFFF4F1E6.toInt(), s * 0.12f); c.drawLine(m0.x, m0.y, cx, cy, p)
        fill(p, col("a")); c.drawCircle(cx, cy, s * 0.5f, p)
        val path = Path(); dcSpiral(path, cx, cy, s * 0.48f, 2.5f, TAU * sp * t)
        stroke(p, col("b"), s * 0.1f); c.drawPath(path, p)
        stroke(p, dcInk(col("a"), 0.3f), s * 0.04f); c.drawCircle(cx, cy, s * 0.5f, p)
        true
    }
    decal(
        ModType.SNORKEL, "Snorkel", "A diving mask over the eyes and a snorkel tube, bubbling.",
        listOf(size("Mask size", 0.5f), speed("Bubbles", 0, 6, 2), lineW(), lineSoft()), "Between the eyes",
        listOf(col("color", "Mask", 0xFF22B8CF), col("tube", "Tube", 0xFFFFD23F)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val wd = bounds.width() * (0.22f + p("size") * 0.2f); val hh = wd * 0.55f
        val r = RectF(e.x - wd, e.y - hh / 2f, e.x + wd, e.y + hh / 2f)
        fill(p, 0x40BFE6FF); c.drawRoundRect(r, hh * 0.35f, hh * 0.35f, p)
        stroke(p, col("color"), hh * 0.14f); c.drawRoundRect(r, hh * 0.35f, hh * 0.35f, p)
        val tx = r.right + hh * 0.15f
        stroke(p, col("tube"), hh * 0.16f); val tb = Path(); tb.moveTo(e.x + wd * 0.3f, e.y + hh * 1.1f); tb.quadTo(tx, e.y + hh * 1.2f, tx, e.y); tb.lineTo(tx, e.y - hh * 1.4f); c.drawPath(tb, p)
        if (sp != 0) for (k in 0..2) {
            val q = fr(sp * t + k / 3f); stroke(p, fade(0xFFBFE6FF.toInt(), 1f - q), hh * 0.04f)
            c.drawCircle(tx + hh * 0.2f * sin(TAU * q), e.y - hh * 1.5f - q * hh * 1.5f, hh * (0.08f + 0.06f * q), p)
        }
        true
    }
    decal(
        ModType.MEDAL, "Medal", "A gold medal on a ribbon around the neck, swinging.",
        listOf(size("Medal size", 0.4f), speed("Swings", 0, 6, 1)), "Neck",
        listOf(col("color", "Medal", 0xFFFFC21A), col("ribbon", "Ribbon", 0xFF2E7DFF)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.85f); val s = rad * (0.12f + p("size") * 0.25f)
        dcTurned(c, dcWob(8f), n0.x, n0.y - s) {
            val my = n0.y + s * 0.6f
            fill(p, col("ribbon")); c.drawPath(dcPoly(Path(), n0.x - s * 0.7f, n0.y - s, n0.x - s * 0.4f, n0.y - s, n0.x + s * 0.12f, my, n0.x - s * 0.12f, my), p)
            fill(p, dcInk(col("ribbon"), 0.2f)); c.drawPath(dcPoly(Path(), n0.x + s * 0.7f, n0.y - s, n0.x + s * 0.4f, n0.y - s, n0.x - s * 0.12f, my, n0.x + s * 0.12f, my), p)
            dcBall(c, p, n0.x, my + s * 0.3f, s * 0.42f, col("color"))
            val st = Path(); star(st, n0.x, my + s * 0.3f, s * 0.22f); fill(p, dcInk(col("color"), 0.25f)); c.drawPath(st, p)
        }
        true
    }
    decal(
        ModType.CHOKER, "Choker", "A black choker around the neck with a little heart charm.",
        listOf(size("Charm size", 0.4f), speed("Swings", 0, 6, 1), lineW(), lineSoft()), "Neck",
        listOf(col("color", "Band", 0xFF141414), col("charm", "Charm", 0xFFFF4FA0)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.85f); val wd = bounds.width() * 0.15f; val s = rad * (0.04f + p("size") * 0.08f)
        stroke(p, col("color"), s * 0.6f); val path = Path(); path.moveTo(n0.x - wd, n0.y - s); path.quadTo(n0.x, n0.y + s, n0.x + wd, n0.y - s); c.drawPath(path, p)
        dcTurned(c, dcWob(15f), n0.x, n0.y) {
            stroke(p, 0xFFC9CDD6.toInt(), s * 0.15f); c.drawCircle(n0.x, n0.y + s * 0.5f, s * 0.25f, p)
            heart(path, n0.x, n0.y + s * 1.3f, s * 0.6f); dcShape(c, p, path, col("charm"), s * 0.08f)
        }
        true
    }
    decal(
        ModType.EAR_FLOWER, "Flower behind the ear", "A big flower tucked behind the ear with a leaf.",
        listOf(size("Flower size", 0.4f), speed("Sways", 0, 6, 1)), "Where it sits",
        listOf(col("color", "Petals", 0xFFFF6FA0), col("mid", "Middle", 0xFFFFD23F), col("leaf", "Leaf", 0xFF4CAF50)),
    ) { c, p ->
        val an = anchorAt(0.78f, 0.3f); val s = rad * (0.15f + p("size") * 0.3f)
        dcTurned(c, dcWob(8f), an.x, an.y) {
            val lf = Path(); lf.moveTo(an.x, an.y); lf.quadTo(an.x + s * 0.5f, an.y + s * 0.1f, an.x + s * 0.8f, an.y + s * 0.5f); lf.quadTo(an.x + s * 0.3f, an.y + s * 0.5f, an.x, an.y); lf.close()
            dcShape(c, p, lf, col("leaf"), s * 0.03f)
            dcFlower(c, p, an.x, an.y, s, col("color"), col("mid"), 0.3f)
        }
        true
    }
}
