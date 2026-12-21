package com.subspace.stickerlab.anim

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.subspace.stickerlab.data.ColorSpec
import com.subspace.stickerlab.data.ModBlend
import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.TrackHint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The sixth set: 100 decals (the Decals tab of the add-effect menu). Each is drawn on or around the
 * element (a hat on the head, glasses on the eyes, a badge beside it), placed by its anchor or by a
 * spot of the element's bounds. Everything that moves repeats a whole number of times per loop.
 * Face, headwear, accessories and floating things here; bubbles, badges, game UI and doodles in
 * GenFxDecals2.kt.
 */

internal val DC_BLACK = 0xFF000000.toInt()
internal val DC_SIDES = floatArrayOf(-1f, 1f)

/** Registers a decal: drawn over the element ([ModBlend.OVER]), not clipped to it unless [clip]. */
internal fun GenReg.decal(
    type: ModType, label: String, description: String, params: List<ParamSpec>, anchor: String?,
    colors: List<ColorSpec> = emptyList(), text: String? = null, clip: Boolean = false, f: Gx.(c: Canvas, p: Paint) -> Boolean,
) = fx(type, label, ModGroup.REACTION, description, params, draw(f), colors, ModBlend.OVER, clip, anchor, text)

/** A darker shade of [c] for outlines. */
internal fun Gx.dcInk(c: Int, k: Float = 0.45f) = mix(c, DC_BLACK, k)

/** The eye / cheek distance from the middle (the "gap" setting). */
internal fun Gx.dcGap() = bounds.width() * (0.1f + p("gap") * 0.3f)

/** [amp] × a wobble of [k] swings per loop (0 when [k] is 0). */
internal fun Gx.dcWob(amp: Float, k: Int = sp, ph: Float = 0f) = if (k == 0) 0f else amp * osc(k, ph)

/** Grows in with an overshoot over the first [d] of [q], then stays at 1. */
internal fun Gx.dcPop(q: Float, d: Float = 0.15f) = if (q >= d) 1f else easeOutBack(q / d)

/** Fades in over the first [inn] of [q] and out over the last [out]. */
internal fun Gx.dcLife(q: Float, inn: Float = 0.1f, out: Float = 0.25f) = sm(0f, inn, q) * (1f - sm(1f - out, 1f, q))

/** 0 outside [lo]..[hi], a sine hump inside. */
internal fun dcBump(x: Float, lo: Float, hi: Float): Float = if (x <= lo || x >= hi) 0f else sin(PIF * (x - lo) / (hi - lo))

/** Runs [body] with the canvas turned by [deg] degrees around ([x], [y]). */
internal inline fun dcTurned(c: Canvas, deg: Float, x: Float, y: Float, body: () -> Unit) {
    c.save(); c.rotate(deg, x, y); body(); c.restore()
}

/** Runs [body] with the canvas scaled by [sx], [sy] around ([x], [y]). */
internal inline fun dcScaled(c: Canvas, sx: Float, sy: Float, x: Float, y: Float, body: () -> Unit) {
    c.save(); c.scale(sx, sy, x, y); body(); c.restore()
}

/** A drop (point up) centered at ([x], [y]), [s] wide. */
internal fun dcDrop(path: Path, x: Float, y: Float, s: Float) {
    path.reset()
    path.moveTo(x, y - s * 1.4f)
    path.cubicTo(x + s * 0.2f, y - s * 0.8f, x + s, y - s * 0.2f, x + s, y + s * 0.25f)
    path.cubicTo(x + s, y + s * 0.85f, x + s * 0.55f, y + s * 1.1f, x, y + s * 1.1f)
    path.cubicTo(x - s * 0.55f, y + s * 1.1f, x - s, y + s * 0.85f, x - s, y + s * 0.25f)
    path.cubicTo(x - s, y - s * 0.2f, x - s * 0.2f, y - s * 0.8f, x, y - s * 1.4f)
    path.close()
}

/** A rounded bubble ([r]) with a tail to ([tx], [ty]). */
internal fun dcBubble(path: Path, r: RectF, tx: Float, ty: Float) {
    path.reset()
    val rr = min(r.width(), r.height()) * 0.45f
    path.addRoundRect(r, rr, rr, Path.Direction.CW)
    val bx = r.centerX() + (tx - r.centerX()) * 0.3f; val tw = r.width() * 0.1f
    val tail = Path(); tail.moveTo(bx - tw, r.bottom - 1f); tail.lineTo(tx, ty); tail.lineTo(bx + tw, r.bottom - 1f); tail.close()
    path.op(tail, Path.Op.UNION)
}

/** The width of [s] in bold at [size]. */
internal fun dcTextW(p: Paint, s: String, size: Float): Float {
    p.reset(); p.textSize = size; p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    return p.measureText(s)
}

/** The text size that fits [s] into [maxW] px wide, at most [maxH]. */
internal fun dcFit(p: Paint, s: String, maxW: Float, maxH: Float): Float = min(maxH, maxW * 100f / max(1f, dcTextW(p, s, 100f)))

/** A five-petal flower at ([x], [y]), [s] across. */
internal fun Gx.dcFlower(c: Canvas, p: Paint, x: Float, y: Float, s: Float, petal: Int, mid: Int, turn: Float = 0f) {
    fill(p, petal)
    for (k in 0 until 5) {
        val a = turn + TAU * k / 5f
        c.drawCircle(x + cos(a) * s * 0.32f, y + sin(a) * s * 0.32f, s * 0.24f, p)
    }
    fill(p, mid); c.drawCircle(x, y, s * 0.17f, p)
}

/** The decals of the sixth set (with [decalFx2]). */
internal fun GenReg.decalFx() {
    faceDecals(); headDecals(); wearDecals(); aroundDecals()
}

internal fun GenReg.hatParams(label: String = "Hat size", tilt: Float = 0f, def: Float = 0.4f): List<ParamSpec> =
    listOf(size(label, def), ang("tilt", "Tilt", tilt), speed("Wobbles", 0, 8, 1))

internal fun GenReg.gapParam(def: Float = 0.45f, label: String = "Eye distance") = f("gap", label, 0f, 1f, def, TrackHint.WIDTH)

// ---- face & eyes ---------------------------------------------------------------------------------

private fun GenReg.faceDecals() {
    decal(
        ModType.BLUSH, "Blush", "Rosy cheeks with little shy lines, glowing softly.",
        listOf(size("Blush size", 0.4f), gapParam(0.5f, "Cheek distance"), speed("Pulses", 0, 4, 1), lineW(), lineSoft()),
        "Between the cheeks", listOf(col("color", "Blush", 0xFFFF7A9A)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.55f); val s = rad * (0.08f + p("size") * 0.2f); val g = dcGap(); val cc = col("color")
        val a = if (sp == 0) 1f else 0.7f + 0.3f * pulse()
        for (side in DC_SIDES) {
            val x = e.x + side * g
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(x, e.y, s * 1.3f, intArrayOf(fade(cc, 0.8f * a), fade(cc, 0f)), null, Shader.TileMode.CLAMP)
            c.drawOval(x - s * 1.3f, e.y - s * 0.8f, x + s * 1.3f, e.y + s * 0.8f, p); p.shader = null
            stroke(p, fade(dcInk(cc, 0.25f), a), s * 0.1f)
            for (k in -1..1) c.drawLine(x + k * s * 0.4f - s * 0.1f, e.y + s * 0.22f, x + k * s * 0.4f + s * 0.1f, e.y - s * 0.22f, p)
        }
        true
    }
    decal(
        ModType.SWEAT_DROP, "Sweat drop", "A big anime sweat drop sliding down beside the head.",
        listOf(size("Drop size", 0.4f), speed("Slides", 0, 4, 1), lineW(), lineSoft()), "Side of the head", listOf(col("color", "Drop", 0xFF8FD8FF)),
    ) { c, p ->
        val hd = anchorAt(0.85f, 0.15f); val s = rad * (0.07f + p("size") * 0.16f); val cc = col("color")
        val q = if (sp == 0) 0.4f else fr(sp * t)
        val a = if (sp == 0) 1f else dcLife(q, 0.15f, 0.25f)
        val y = hd.y + q * s * 1.5f
        val path = Path(); dcDrop(path, hd.x, y, s)
        fill(p, fade(cc, a)); c.drawPath(path, p)
        stroke(p, fade(dcInk(cc, 0.35f), a), s * 0.12f); c.drawPath(path, p)
        fill(p, fade(-1, 0.85f * a)); c.drawOval(hd.x - s * 0.55f, y - s * 0.1f, hd.x - s * 0.25f, y + s * 0.5f, p)
        true
    }
    decal(
        ModType.GOOGLY_EYES, "Googly eyes", "Big googly eyes over the eyes, the pupils rattling around.",
        listOf(size("Eye size", 0.4f), gapParam(), speed("Rattles", 0, 8, 3), seed(), lineW(), lineSoft()), "Between the eyes",
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val s = rad * (0.09f + p("size") * 0.2f); val g = dcGap()
        for ((ix, side) in DC_SIDES.withIndex()) {
            val x = e.x + side * g
            fill(p, -1); c.drawCircle(x, e.y, s, p)
            stroke(p, DC_BLACK, s * 0.08f); c.drawCircle(x, e.y, s, p)
            val an = PIF / 2f + (if (sp == 0) hash(ix, 1) - 0.5f else 1.4f * osc(sp, hash(ix, 2)) * osc(sp * 2 + 1, hash(ix, 3)))
            val r = s * 0.42f; val px = x + cos(an) * r; val py = e.y + sin(an) * r
            fill(p, DC_BLACK); c.drawCircle(px, py, s * 0.48f, p)
            fill(p, 0xCCFFFFFF.toInt()); c.drawCircle(px - s * 0.15f, py - s * 0.15f, s * 0.1f, p)
        }
        true
    }
    decal(
        ModType.STAR_EYES, "Star eyes", "Starstruck: sparkling stars over the eyes, spinning and pulsing.",
        listOf(size("Star size", 0.4f), gapParam(), speed("Spins", 0, 4, 1), lineW(), lineSoft()), "Between the eyes", listOf(col("color", "Stars", 0xFFFFD23F)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val cc = col("color")
        val s = rad * (0.09f + p("size") * 0.22f) * (if (sp == 0) 1f else 0.9f + 0.15f * pulse(sp * 2))
        val path = Path()
        for (side in DC_SIDES) {
            val x = e.x + side * g
            star(path, x, e.y, s, 5, 0.5f, side * TAU / 5f * sp * t)
            fill(p, cc); c.drawPath(path, p)
            stroke(p, dcInk(cc, 0.4f), s * 0.08f); c.drawPath(path, p)
            fill(p, 0xCCFFFFFF.toInt()); c.drawCircle(x - s * 0.2f, e.y - s * 0.2f, s * 0.12f, p)
        }
        true
    }
    decal(
        ModType.DOLLAR_EYES, "Dollar eyes", "Cha-ching: dollar signs flipping over the eyes (the text is the sign).",
        listOf(size("Sign size", 0.4f), gapParam(), speed("Flips", 0, 8, 2)), "Between the eyes",
        listOf(col("color", "Signs", 0xFF2ECC71)), text = "$",
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.1f + p("size") * 0.25f); val cc = col("color")
        val sym = m.text.ifEmpty { "$" }
        val sy = if (sp == 0) 1f else max(0.05f, abs(cos(TAU * sp * t)))
        for (side in DC_SIDES) {
            val x = e.x + side * g
            dcScaled(c, 1f, sy, x, e.y) { text(c, p, sym, x, e.y, s * 2f, cc, DC_BLACK) }
        }
        true
    }
    decal(
        ModType.X_EYES, "X eyes", "Knocked out: cartoon X's over the eyes, wobbling.",
        listOf(size("X size", 0.4f), gapParam(), speed("Wobbles", 0, 8, 2), lineW(), lineSoft()), "Between the eyes", listOf(col("color", "X", 0xFF1A1A1A)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.06f + p("size") * 0.15f); val cc = col("color")
        for ((ix, side) in DC_SIDES.withIndex()) {
            val x = e.x + side * g
            dcTurned(c, dcWob(12f, sp, ix * 0.5f), x, e.y) {
                for ((col0, wd) in listOf(-1 to 0.55f, cc to 0.32f)) {
                    stroke(p, col0, s * wd)
                    c.drawLine(x - s, e.y - s, x + s, e.y + s, p); c.drawLine(x - s, e.y + s, x + s, e.y - s, p)
                }
            }
        }
        true
    }
    decal(
        ModType.SINGLE_TEAR, "Single tear", "One tear welling up at the eye and rolling down the cheek.",
        listOf(size("Tear size", 0.4f), speed("Tears / loop", 1, 4, 1), lineW(), lineSoft()), "Eye", listOf(col("color", "Tear", 0xFF7FD3FF)),
    ) { c, p ->
        val e = anchorAt(0.38f, 0.42f); val s = rad * (0.03f + p("size") * 0.08f); val cc = col("color")
        val q = fr(sp * t)
        val grow = cl(q / 0.3f); val fall = cl((q - 0.3f) / 0.7f)
        val y = e.y + s + fall * fall * rad * 0.45f; val x = e.x + sin(fall * PIF) * s * 0.6f
        val a = 1f - sm(0.85f, 1f, q)
        if (fall > 0f) { stroke(p, fade(cc, 0.35f * a), s * 0.5f); c.drawLine(e.x, e.y + s, x, y, p) }
        val path = Path(); dcDrop(path, x, y, s * (0.4f + 0.6f * grow))
        fill(p, fade(cc, a)); c.drawPath(path, p)
        fill(p, fade(-1, 0.8f * a)); c.drawCircle(x - s * 0.3f, y, s * 0.2f, p)
        true
    }
    decal(
        ModType.DROOL, "Drool", "A drip of drool stretching from the mouth corner, bobbing.",
        listOf(size("Drip size", 0.4f), speed("Drips", 1, 4, 1), lineW(), lineSoft()), "Mouth corner", listOf(col("color", "Drool", 0xFFB8E8FF)),
    ) { c, p ->
        val m0 = anchorAt(0.62f, 0.72f); val s = rad * (0.03f + p("size") * 0.07f); val cc = col("color")
        val q = fr(sp * t); val sw = sin(PIF * q)
        val len = rad * (0.1f + 0.3f * p("size")) * (0.3f + 0.7f * sw * sw)
        val y = m0.y + len; val a = 1f - sm(0.9f, 1f, q)
        stroke(p, fade(cc, 0.85f * a), s * 0.6f); c.drawLine(m0.x, m0.y, m0.x, y - s, p)
        val path = Path(); dcDrop(path, m0.x, y, s)
        fill(p, fade(cc, a)); c.drawPath(path, p)
        stroke(p, fade(dcInk(cc, 0.3f), a * 0.8f), s * 0.15f); c.drawPath(path, p)
        fill(p, fade(-1, a)); c.drawCircle(m0.x - s * 0.35f, y, s * 0.2f, p)
        true
    }
    decal(
        ModType.SNOT_BUBBLE, "Snot bubble", "The sleepy anime nose bubble: swells and shrinks with each breath, then pops.",
        listOf(size("Bubble size", 0.4f), speed("Breaths", 1, 4, 1), lineW(), lineSoft()), "Nose", listOf(col("color", "Bubble", 0xFF9FE2FF)),
    ) { c, p ->
        val n0 = anchorAt(0.55f, 0.52f); val cc = col("color")
        val q = fr(sp * t)
        val br = 0.35f + 0.65f * (q / 0.92f) * (0.75f + 0.25f * sin(TAU * 3f * q))
        val s = rad * (0.05f + p("size") * 0.18f) * br
        val x = n0.x + s * 0.8f; val y = n0.y + s * 0.3f
        if (q > 0.92f) {
            val k = (q - 0.92f) / 0.08f
            stroke(p, fade(cc, 1f - k), s * 0.06f)
            for (j in 0 until 8) {
                val an = TAU * j / 8f
                c.drawLine(x + cos(an) * s * (0.6f + k), y + sin(an) * s * (0.6f + k), x + cos(an) * s * (0.9f + k * 1.3f), y + sin(an) * s * (0.9f + k * 1.3f), p)
            }
        } else {
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(x - s * 0.3f, y - s * 0.3f, s * 1.2f, intArrayOf(fade(cc, 0.25f), fade(cc, 0.65f)), null, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, s, p); p.shader = null
            stroke(p, fade(dcInk(cc, 0.2f), 0.8f), s * 0.06f); c.drawCircle(x, y, s, p)
            fill(p, 0xDDFFFFFF.toInt()); c.drawOval(x - s * 0.6f, y - s * 0.6f, x - s * 0.2f, y - s * 0.3f, p)
        }
        true
    }
    decal(
        ModType.GLOOM_LINES, "Gloom lines", "Anime shock: dark vertical lines hanging over the face.",
        listOf(n("count", "Lines", 3, 12, 7, TrackHint.PLAIN), f("depth", "Down to", 0f, 1f, 0.5f, TrackHint.HEIGHT), speed("Flickers", 0, 8, 2)),
        "Head", listOf(col("color", "Gloom", 0xFF4B3A8C)), clip = true,
    ) { c, p ->
        val cc = col("color"); val nl = i("count"); val top = bounds.top; val hd = anchorAt(0.5f, 0.1f)
        val bot = top + bounds.height() * (0.15f + p("depth") * 0.6f)
        val wd = bounds.width() * 0.6f; val lw = u * 0.006f
        p.reset(); p.isAntiAlias = true
        p.shader = LinearGradient(0f, top, 0f, bot, fade(cc, 0.35f), fade(cc, 0f), Shader.TileMode.CLAMP)
        c.drawRect(hd.x - wd / 2f, top, hd.x + wd / 2f, bot, p); p.shader = null
        for (k in 0 until nl) {
            val x = hd.x - wd / 2f + wd * (k + 0.5f) / nl
            val len = max(1f, (bot - top) * (0.6f + 0.4f * hash(k, 1)))
            val a = if (sp == 0) 1f else 0.75f + 0.25f * osc(sp, hash(k, 2))
            p.reset(); p.isAntiAlias = true
            p.shader = LinearGradient(x, top, x, top + len, fade(cc, 0.9f * a), fade(cc, 0f), Shader.TileMode.CLAMP)
            c.drawRect(x - lw, top, x + lw, top + len, p); p.shader = null
        }
        true
    }
    decal(
        ModType.TONGUE_OUT, "Tongue out", "A cheeky tongue sticking out of the mouth, wagging.",
        listOf(size("Tongue size", 0.4f), speed("Wags", 0, 8, 2), lineW(), lineSoft()), "Mouth", listOf(col("color", "Tongue", 0xFFFF6F91)),
    ) { c, p ->
        val m0 = anchorAt(0.5f, 0.72f); val s = rad * (0.08f + p("size") * 0.18f); val cc = col("color")
        dcTurned(c, dcWob(14f), m0.x, m0.y) {
            val path = Path()
            path.moveTo(m0.x - s * 0.55f, m0.y); path.lineTo(m0.x - s * 0.55f, m0.y + s * 0.7f)
            path.cubicTo(m0.x - s * 0.55f, m0.y + s * 1.3f, m0.x + s * 0.55f, m0.y + s * 1.3f, m0.x + s * 0.55f, m0.y + s * 0.7f)
            path.lineTo(m0.x + s * 0.55f, m0.y); path.close()
            fill(p, cc); c.drawPath(path, p)
            stroke(p, dcInk(cc, 0.4f), s * 0.08f); c.drawPath(path, p)
            c.drawLine(m0.x, m0.y + s * 0.15f, m0.x, m0.y + s * 0.65f, p)
            fill(p, 0x66FFFFFF); c.drawOval(m0.x - s * 0.4f, m0.y + s * 0.3f, m0.x - s * 0.15f, m0.y + s * 0.6f, p)
        }
        true
    }
    decal(
        ModType.VAMPIRE_FANGS, "Vampire fangs", "Two pointy fangs peeking out of the mouth, with a glint.",
        listOf(size("Fang size", 0.4f), gapParam(0.2f, "Fang distance"), speed("Glints", 0, 4, 1), lineW(), lineSoft()), "Mouth",
    ) { c, p ->
        val m0 = anchorAt(0.5f, 0.7f); val s = rad * (0.04f + p("size") * 0.1f); val g = bounds.width() * (0.02f + p("gap") * 0.2f)
        val path = Path(); val st = Path()
        for ((ix, side) in DC_SIDES.withIndex()) {
            val x = m0.x + side * g
            path.reset(); path.moveTo(x - s * 0.5f, m0.y); path.quadTo(x - s * 0.3f, m0.y + s * 0.9f, x, m0.y + s * 1.5f)
            path.quadTo(x + s * 0.3f, m0.y + s * 0.9f, x + s * 0.5f, m0.y); path.close()
            fill(p, -1); c.drawPath(path, p)
            stroke(p, 0xFF555560.toInt(), s * 0.1f); c.drawPath(path, p)
            val gl = if (sp == 0) 0f else dcBump(fr(sp * t + ix * 0.5f), 0f, 0.2f)
            if (gl > 0f) { fill(p, fade(0xFFFFF3A0.toInt(), gl)); star(st, x + s * 0.4f, m0.y + s * 0.4f, s * 0.7f * gl, 4, 0.25f); c.drawPath(st, p) }
        }
        true
    }
    decal(
        ModType.FRECKLES, "Freckles", "A sprinkle of freckles across both cheeks.",
        listOf(n("count", "Freckles", 3, 15, 7, TrackHint.PLAIN), size("Spread", 0.4f), gapParam(0.45f, "Cheek distance"), seed()),
        "Between the cheeks", listOf(col("color", "Freckles", 0xFFA0643C)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.52f); val g = dcGap(); val spr = rad * (0.06f + p("size") * 0.12f)
        fill(p, fade(col("color"), 0.8f))
        for ((ix, side) in DC_SIDES.withIndex()) for (k in 0 until i("count")) {
            val x = e.x + side * g + (hash(k, ix, 1) - 0.5f) * spr * 2f
            val y = e.y + (hash(k, ix, 2) - 0.5f) * spr
            c.drawCircle(x, y, u * (0.004f + 0.004f * hash(k, ix, 3)), p)
        }
        true
    }
}

// ---- hats & headwear -----------------------------------------------------------------------------

private fun GenReg.headDecals() {
    decal(
        ModType.TOP_HAT, "Top hat", "A tall black top hat with a red band, very distinguished.",
        hatParams(tilt = -8f), "Head top", listOf(col("color", "Hat", 0xFF1E1E24), col("band", "Band", 0xFFC62828)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.03f); val s = rad * (0.22f + p("size") * 0.45f)
        dcTurned(c, p("tilt") + dcWob(5f), hd.x, hd.y) {
            fill(p, col("color"))
            c.drawRoundRect(hd.x - s * 0.78f, hd.y - s * 0.16f, hd.x + s * 0.78f, hd.y + s * 0.04f, s * 0.08f, s * 0.08f, p)
            c.drawRect(hd.x - s * 0.46f, hd.y - s * 1.15f, hd.x + s * 0.46f, hd.y - s * 0.1f, p)
            fill(p, col("band")); c.drawRect(hd.x - s * 0.46f, hd.y - s * 0.4f, hd.x + s * 0.46f, hd.y - s * 0.2f, p)
            fill(p, 0x30FFFFFF); c.drawRect(hd.x - s * 0.36f, hd.y - s * 1.1f, hd.x - s * 0.24f, hd.y - s * 0.44f, p)
        }
        true
    }
    decal(
        ModType.COWBOY_HAT, "Cowboy hat", "A wide brown cowboy hat with a curled brim. Yeehaw.",
        hatParams(tilt = 6f) + listOf(lineW(), lineSoft()), "Head top", listOf(col("color", "Hat", 0xFFA0672E), col("band", "Band", 0xFF4A2C12)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.25f + p("size") * 0.5f); val cc = col("color")
        dcTurned(c, p("tilt") + dcWob(6f), hd.x, hd.y) {
            val crown = Path()
            crown.moveTo(hd.x - s * 0.45f, hd.y - s * 0.1f)
            crown.cubicTo(hd.x - s * 0.5f, hd.y - s * 0.7f, hd.x - s * 0.3f, hd.y - s * 0.8f, hd.x, hd.y - s * 0.65f)
            crown.cubicTo(hd.x + s * 0.3f, hd.y - s * 0.8f, hd.x + s * 0.5f, hd.y - s * 0.7f, hd.x + s * 0.45f, hd.y - s * 0.1f); crown.close()
            fill(p, cc); c.drawPath(crown, p)
            stroke(p, dcInk(cc), s * 0.04f); c.drawPath(crown, p)
            fill(p, col("band")); c.drawRect(hd.x - s * 0.47f, hd.y - s * 0.28f, hd.x + s * 0.47f, hd.y - s * 0.14f, p)
            val brim = Path()
            brim.moveTo(hd.x - s * 1.05f, hd.y - s * 0.32f)
            brim.quadTo(hd.x - s * 0.9f, hd.y + s * 0.05f, hd.x, hd.y + s * 0.02f)
            brim.quadTo(hd.x + s * 0.9f, hd.y + s * 0.05f, hd.x + s * 1.05f, hd.y - s * 0.32f)
            brim.quadTo(hd.x + s * 0.8f, hd.y - s * 0.1f, hd.x, hd.y - s * 0.12f)
            brim.quadTo(hd.x - s * 0.8f, hd.y - s * 0.1f, hd.x - s * 1.05f, hd.y - s * 0.32f); brim.close()
            fill(p, cc); c.drawPath(brim, p)
            stroke(p, dcInk(cc), s * 0.04f); c.drawPath(brim, p)
        }
        true
    }
    decal(
        ModType.WIZARD_HAT, "Wizard hat", "A tall pointy wizard hat with stars, its tip bending.",
        hatParams(tilt = 5f) + listOf(lineW(), lineSoft()), "Head top", listOf(col("color", "Hat", 0xFF3B2A8F), col("stars", "Stars", 0xFFFFD54A)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.04f); val s = rad * (0.25f + p("size") * 0.5f); val cc = col("color")
        val bend = s * (0.25f + (if (sp == 0) 0f else 0.15f * osc(sp)))
        dcTurned(c, p("tilt"), hd.x, hd.y) {
            val cone = Path()
            cone.moveTo(hd.x - s * 0.5f, hd.y - s * 0.05f)
            cone.quadTo(hd.x - s * 0.2f, hd.y - s * 0.8f, hd.x + bend, hd.y - s * 1.45f)
            cone.quadTo(hd.x + s * 0.15f, hd.y - s * 0.7f, hd.x + s * 0.5f, hd.y - s * 0.05f); cone.close()
            fill(p, cc); c.drawPath(cone, p)
            stroke(p, dcInk(cc), s * 0.035f); c.drawPath(cone, p)
            val st = Path(); fill(p, col("stars"))
            star(st, hd.x - s * 0.12f, hd.y - s * 0.45f, s * 0.1f); c.drawPath(st, p)
            star(st, hd.x + s * 0.15f, hd.y - s * 0.75f, s * 0.07f); c.drawPath(st, p)
            c.drawCircle(hd.x + s * 0.2f, hd.y - s * 0.3f, s * 0.03f, p)
            fill(p, dcInk(cc, 0.2f)); c.drawOval(hd.x - s * 0.85f, hd.y - s * 0.15f, hd.x + s * 0.85f, hd.y + s * 0.08f, p)
        }
        true
    }
    decal(
        ModType.SANTA_HAT, "Santa hat", "A red Santa hat with white fur, its pompom swinging.",
        hatParams(tilt = -6f) + listOf(lineW(), lineSoft()), "Head top", listOf(col("color", "Hat", 0xFFD62828), col("fur", "Fur", 0xFFF7F7F7)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.22f + p("size") * 0.45f); val cc = col("color")
        val sw = s * (if (sp == 0) 0f else 0.12f * osc(sp))
        dcTurned(c, p("tilt"), hd.x, hd.y) {
            val tipX = hd.x + s * 0.75f + sw; val tipY = hd.y - s * 0.55f
            val cone = Path()
            cone.moveTo(hd.x - s * 0.6f, hd.y - s * 0.1f)
            cone.cubicTo(hd.x - s * 0.4f, hd.y - s * 1.2f, hd.x + s * 0.5f, hd.y - s * 1.1f, tipX, tipY)
            cone.cubicTo(hd.x + s * 0.4f, hd.y - s * 0.75f, hd.x + s * 0.45f, hd.y - s * 0.4f, hd.x + s * 0.6f, hd.y - s * 0.1f); cone.close()
            fill(p, cc); c.drawPath(cone, p)
            stroke(p, dcInk(cc, 0.3f), s * 0.03f); c.drawPath(cone, p)
            fill(p, col("fur"))
            c.drawRoundRect(hd.x - s * 0.7f, hd.y - s * 0.25f, hd.x + s * 0.7f, hd.y + s * 0.05f, s * 0.15f, s * 0.15f, p)
            c.drawCircle(tipX, tipY + s * 0.05f, s * 0.14f, p)
        }
        true
    }
    decal(
        ModType.BASEBALL_CAP, "Baseball cap", "A sporty cap with its visor to the side (Side: −1 left, 1 right, 0 front).",
        listOf(size("Cap size", 0.4f), f("side", "Visor side", -1f, 1f, 1f, TrackHint.WIDTH), speed("Wobbles", 0, 8, 0), lineW(), lineSoft()),
        "Head top", listOf(col("color", "Cap", 0xFF1F6FEB), col("visor", "Visor", 0xFF0D3B8C)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.06f); val s = rad * (0.22f + p("size") * 0.45f); val sd = p("side"); val cc = col("color")
        dcTurned(c, dcWob(4f), hd.x, hd.y) {
            fill(p, col("visor"))
            val vx = hd.x + sd * s * 0.55f
            c.drawOval(vx - s * 0.6f, hd.y - s * 0.12f, vx + s * 0.6f, hd.y + s * 0.12f, p)
            c.drawArc(RectF(hd.x - s * 0.55f, hd.y - s * 0.6f, hd.x + s * 0.55f, hd.y + s * 0.6f), 180f, 180f, true, p.apply { color = cc })
            stroke(p, dcInk(cc, 0.3f), s * 0.03f)
            c.drawLine(hd.x, hd.y - s * 0.6f, hd.x, hd.y, p)
            c.drawArc(RectF(hd.x - s * 0.3f, hd.y - s * 0.6f, hd.x + s * 0.3f, hd.y + s * 0.6f), 180f, 180f, false, p)
            fill(p, dcInk(cc, 0.3f)); c.drawCircle(hd.x, hd.y - s * 0.6f, s * 0.05f, p)
        }
        true
    }
    decal(
        ModType.BEANIE, "Beanie", "A cozy knitted beanie with a bouncing pompom.",
        hatParams() + listOf(lineW(), lineSoft()), "Head top", listOf(col("color", "Beanie", 0xFFE8743B), col("cuff", "Cuff", 0xFFC2551F)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.07f); val s = rad * (0.22f + p("size") * 0.45f); val cc = col("color")
        val bob = if (sp == 0) 0f else s * 0.06f * abs(osc(sp))
        dcTurned(c, p("tilt"), hd.x, hd.y) {
            fill(p, cc); c.drawArc(RectF(hd.x - s * 0.6f, hd.y - s * 0.85f, hd.x + s * 0.6f, hd.y + s * 0.6f), 180f, 180f, true, p)
            stroke(p, dcInk(cc, 0.2f), s * 0.025f)
            for (k in -3..3) c.drawLine(hd.x + k * s * 0.15f, hd.y - s * 0.1f, hd.x + k * s * 0.11f, hd.y - s * 0.65f * (1f - abs(k) / 5f), p)
            fill(p, col("cuff")); c.drawRoundRect(hd.x - s * 0.65f, hd.y - s * 0.22f, hd.x + s * 0.65f, hd.y + s * 0.05f, s * 0.08f, s * 0.08f, p)
            stroke(p, dcInk(col("cuff"), 0.25f), s * 0.02f)
            for (k in -6..6) c.drawLine(hd.x + k * s * 0.1f, hd.y - s * 0.2f, hd.x + k * s * 0.1f, hd.y + s * 0.03f, p)
            fill(p, -1); c.drawCircle(hd.x, hd.y - s * 0.85f - bob, s * 0.17f, p)
        }
        true
    }
    decal(
        ModType.CHEF_HAT, "Chef hat", "A puffy white chef's toque.",
        hatParams() + listOf(lineW(), lineSoft()), "Head top", listOf(col("color", "Hat", 0xFFFDFDFD)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.22f + p("size") * 0.45f); val cc = col("color")
        val puff = if (sp == 0) 1f else 1f + 0.04f * osc(sp)
        dcTurned(c, p("tilt"), hd.x, hd.y) {
            val edge = dcInk(cc, 0.25f)
            for (pass in 0..1) {
                if (pass == 0) stroke(p, edge, s * 0.06f) else fill(p, cc)
                c.drawCircle(hd.x - s * 0.32f, hd.y - s * 0.65f, s * 0.3f * puff, p)
                c.drawCircle(hd.x + s * 0.32f, hd.y - s * 0.65f, s * 0.3f * puff, p)
                c.drawCircle(hd.x, hd.y - s * 0.85f, s * 0.36f * puff, p)
                c.drawRect(hd.x - s * 0.4f, hd.y - s * 0.6f, hd.x + s * 0.4f, hd.y, p)
            }
            stroke(p, edge, s * 0.025f)
            c.drawLine(hd.x - s * 0.4f, hd.y - s * 0.22f, hd.x + s * 0.4f, hd.y - s * 0.22f, p)
            for (k in -1..1) c.drawLine(hd.x + k * s * 0.18f, hd.y - s * 0.22f, hd.x + k * s * 0.2f, hd.y - s * 0.55f, p)
        }
        true
    }
    decal(
        ModType.PROPELLER_CAP, "Propeller cap", "A two-tone beanie cap with a spinning propeller.",
        listOf(size("Cap size", 0.4f), ang("tilt", "Tilt", 0f), speed("Spins", 0, 16, 4), lineW(), lineSoft()), "Head top",
        listOf(col("a", "Cap", 0xFFE53935), col("b", "Stripes", 0xFFFFD23F), col("c", "Propeller", 0xFF2E7DFF)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.06f); val s = rad * (0.2f + p("size") * 0.4f)
        dcTurned(c, p("tilt"), hd.x, hd.y) {
            val dome = RectF(hd.x - s * 0.55f, hd.y - s * 0.55f, hd.x + s * 0.55f, hd.y + s * 0.55f)
            for (k in 0 until 4) {
                fill(p, if (k % 2 == 0) col("a") else col("b"))
                c.drawArc(dome, 180f + k * 45f, 45f, true, p)
            }
            stroke(p, 0x40000000, s * 0.03f); c.drawArc(dome, 180f, 180f, true, p)
            stroke(p, 0xFF333333.toInt(), s * 0.05f); c.drawLine(hd.x, hd.y - s * 0.55f, hd.x, hd.y - s * 0.8f, p)
            val sx = cos(TAU * sp * t)
            fill(p, col("c"))
            c.drawOval(hd.x - s * 0.6f * abs(sx), hd.y - s * 0.86f, hd.x + s * 0.6f * abs(sx), hd.y - s * 0.76f, p)
            fill(p, 0xFF333333.toInt()); c.drawCircle(hd.x, hd.y - s * 0.81f, s * 0.05f, p)
        }
        true
    }
    decal(
        ModType.BUNNY_EARS, "Bunny ears", "Tall bunny ears, one of them flopping.",
        listOf(size("Ear size", 0.4f), gapParam(0.35f, "Ear distance"), speed("Flops", 0, 6, 1), lineW(), lineSoft()), "Head top",
        listOf(col("fur", "Fur", 0xFFF5F0F0), col("inner", "Inside", 0xFFFFA8C0)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.15f + p("size") * 0.3f); val g = bounds.width() * (0.05f + p("gap") * 0.25f)
        for ((ix, side) in DC_SIDES.withIndex()) {
            val bx = hd.x + side * g
            val flop = if (ix == 1) 25f + (if (sp == 0) 0f else 20f * (0.5f + 0.5f * osc(sp))) else 0f
            dcTurned(c, side * (8f + flop), bx, hd.y) {
                fill(p, col("fur")); c.drawOval(bx - s * 0.3f, hd.y - s * 1.9f, bx + s * 0.3f, hd.y + s * 0.1f, p)
                stroke(p, 0x40000000, s * 0.04f); c.drawOval(bx - s * 0.3f, hd.y - s * 1.9f, bx + s * 0.3f, hd.y + s * 0.1f, p)
                fill(p, col("inner")); c.drawOval(bx - s * 0.15f, hd.y - s * 1.65f, bx + s * 0.15f, hd.y - s * 0.15f, p)
            }
        }
        true
    }
    decal(
        ModType.BEAR_EARS, "Bear ears", "Round teddy bear ears on top of the head, wiggling.",
        listOf(size("Ear size", 0.4f), gapParam(0.5f, "Ear distance"), speed("Wiggles", 0, 6, 1), lineW(), lineSoft()), "Head top",
        listOf(col("fur", "Fur", 0xFF8B5A2B), col("inner", "Inside", 0xFFD9A066)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.06f); val s = rad * (0.1f + p("size") * 0.2f); val g = bounds.width() * (0.12f + p("gap") * 0.25f)
        for ((ix, side) in DC_SIDES.withIndex()) {
            val bx = hd.x + side * g; val by = hd.y - s * 0.4f
            dcTurned(c, dcWob(10f, sp, ix * 0.5f), bx, hd.y) {
                fill(p, col("fur")); c.drawCircle(bx, by, s, p)
                stroke(p, dcInk(col("fur"), 0.35f), s * 0.07f); c.drawCircle(bx, by, s, p)
                fill(p, col("inner")); c.drawCircle(bx, by + s * 0.1f, s * 0.55f, p)
            }
        }
        true
    }
    decal(
        ModType.FLOWER_CROWN, "Flower crown", "A ring of little flowers and leaves across the head.",
        listOf(size("Flower size", 0.4f), n("count", "Flowers", 3, 9, 5, TrackHint.PLAIN), speed("Sways", 0, 4, 1), seed(), lineW(), lineSoft()), "Head top",
        listOf(col("a", "Flowers", 0xFFFF8FB1), col("b", "Flowers 2", 0xFFFFE066), col("leaf", "Leaves", 0xFF5DBB63)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.08f); val nf = i("count"); val s = rad * (0.1f + p("size") * 0.18f)
        val wd = bounds.width() * 0.45f
        dcTurned(c, dcWob(4f), hd.x, hd.y) {
            stroke(p, col("leaf"), s * 0.12f)
            val arc = Path(); arc.moveTo(hd.x - wd, hd.y + s * 0.3f); arc.quadTo(hd.x, hd.y - s * 1.2f, hd.x + wd, hd.y + s * 0.3f)
            c.drawPath(arc, p)
            for (k in 0 until nf) {
                val q = (k + 0.5f) / nf; val x = hd.x - wd + 2f * wd * q
                val y = hd.y + s * 0.3f - 4f * q * (1f - q) * s * 0.75f
                fill(p, col("leaf")); c.drawOval(x + s * 0.1f, y - s * 0.12f, x + s * 0.6f, y + s * 0.12f, p)
                dcFlower(c, p, x, y, s, if (k % 2 == 0) col("a") else col("b"), 0xFFFFF6D5.toInt(), hash(k, 1) * TAU)
            }
        }
        true
    }
    decal(
        ModType.HEADPHONES, "Headphones", "Big headphones over the ears, bumping to the beat.",
        listOf(size("Size", 0.5f), speed("Beats", 0, 16, 4), lineW(), lineSoft()), "Head",
        listOf(col("color", "Headphones", 0xFF26262E), col("accent", "Accent", 0xFFFF3D7F)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.35f); val wd = bounds.width() * (0.35f + p("size") * 0.2f); val cc = col("color")
        val bump = if (sp == 0) 1f else 1f + 0.08f * (1f - fr(sp * t)).let { it * it }
        val s = wd * 0.35f * bump
        stroke(p, cc, s * 0.22f); p.style = Paint.Style.STROKE
        c.drawArc(RectF(hd.x - wd, hd.y - wd * 1.1f, hd.x + wd, hd.y + wd * 0.9f), 195f, 150f, false, p)
        for (side in DC_SIDES) {
            val x = hd.x + side * wd
            fill(p, cc); c.drawRoundRect(x - s * 0.35f, hd.y - s * 0.6f, x + s * 0.35f, hd.y + s * 0.6f, s * 0.3f, s * 0.3f, p)
            fill(p, col("accent")); c.drawRoundRect(x - s * 0.2f, hd.y - s * 0.4f, x + s * 0.2f, hd.y + s * 0.4f, s * 0.18f, s * 0.18f, p)
        }
        true
    }
    decal(
        ModType.UNICORN_HORN, "Unicorn horn", "A spiraled rainbow-gold unicorn horn with sparkles.",
        listOf(size("Horn size", 0.4f), ang("tilt", "Tilt", 0f), speed("Sparkles", 0, 6, 2), lineW(), lineSoft()), "Forehead",
        listOf(col("color", "Horn", 0xFFFFE08A), col("swirl", "Swirl", 0xFFFF9ED8)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.08f); val s = rad * (0.15f + p("size") * 0.35f); val cc = col("color")
        dcTurned(c, p("tilt"), hd.x, hd.y) {
            val cone = Path(); cone.moveTo(hd.x - s * 0.25f, hd.y); cone.lineTo(hd.x, hd.y - s * 1.4f); cone.lineTo(hd.x + s * 0.25f, hd.y); cone.close()
            fill(p, cc); c.drawPath(cone, p)
            c.save(); c.clipPath(cone)
            stroke(p, col("swirl"), s * 0.08f)
            for (k in 0 until 6) { val y = hd.y - s * 0.2f * (k + 0.5f); c.drawLine(hd.x - s * 0.3f, y + s * 0.06f, hd.x + s * 0.3f, y - s * 0.1f, p) }
            c.restore()
            stroke(p, dcInk(cc, 0.3f), s * 0.03f); c.drawPath(cone, p)
        }
        if (sp != 0) {
            val st = Path()
            for (k in 0 until 3) {
                val q = fr(sp * t + k / 3f); val gl = sin(PIF * q)
                fill(p, fade(-1, gl)); star(st, hd.x + (hash(k, 1) - 0.5f) * s, hd.y - s * (0.3f + 1.1f * hash(k, 2)), s * 0.15f * gl, 4, 0.3f)
                c.drawPath(st, p)
            }
        }
        true
    }
    decal(
        ModType.ANTENNAE, "Antennae", "Two springy alien antennae with balls on top, boinging.",
        listOf(size("Length", 0.4f), gapParam(0.3f, "Distance"), speed("Boings", 0, 8, 2), lineW(), lineSoft()), "Head top",
        listOf(col("color", "Stalks", 0xFF2B2B35), col("ball", "Balls", 0xFF7CFC6A)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.04f); val s = rad * (0.2f + p("size") * 0.5f); val g = bounds.width() * (0.04f + p("gap") * 0.2f)
        for ((ix, side) in DC_SIDES.withIndex()) {
            val bx = hd.x + side * g
            val sw = side * s * 0.35f + (if (sp == 0) 0f else s * 0.18f * osc(sp, ix * 0.25f))
            val tx = bx + sw; val ty = hd.y - s
            stroke(p, col("color"), s * 0.05f)
            val path = Path(); path.moveTo(bx, hd.y); path.quadTo(bx, hd.y - s * 0.6f, tx, ty); c.drawPath(path, p)
            fill(p, col("ball")); c.drawCircle(tx, ty, s * 0.12f, p)
            fill(p, 0x99FFFFFF.toInt()); c.drawCircle(tx - s * 0.04f, ty - s * 0.04f, s * 0.04f, p)
        }
        true
    }
    decal(
        ModType.GRAD_CAP, "Graduation cap", "A mortarboard with a swinging tassel. Congrats!",
        hatParams(tilt = -6f) + listOf(lineW(), lineSoft()), "Head top", listOf(col("color", "Cap", 0xFF1C1C22), col("tassel", "Tassel", 0xFFFFC21A)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.22f + p("size") * 0.45f); val cc = col("color")
        dcTurned(c, p("tilt"), hd.x, hd.y) {
            fill(p, cc); c.drawRect(hd.x - s * 0.4f, hd.y - s * 0.35f, hd.x + s * 0.4f, hd.y, p)
            val top = Path(); top.moveTo(hd.x - s, hd.y - s * 0.42f); top.lineTo(hd.x, hd.y - s * 0.68f); top.lineTo(hd.x + s, hd.y - s * 0.42f)
            top.lineTo(hd.x, hd.y - s * 0.18f); top.close()
            fill(p, mix(cc, -1, 0.08f)); c.drawPath(top, p)
            stroke(p, 0x40FFFFFF, s * 0.02f); c.drawPath(top, p)
            val sw = 0.2f + (if (sp == 0) 0f else 0.25f * osc(sp))
            val ex = hd.x + s * 0.7f + s * 0.25f * sin(sw); val ey = hd.y - s * 0.43f + s * 0.45f * cos(sw)
            stroke(p, col("tassel"), s * 0.03f); c.drawLine(hd.x, hd.y - s * 0.43f, hd.x + s * 0.7f, hd.y - s * 0.43f, p)
            c.drawLine(hd.x + s * 0.7f, hd.y - s * 0.43f, ex, ey, p)
            fill(p, col("tassel")); c.drawRoundRect(ex - s * 0.05f, ey - s * 0.02f, ex + s * 0.05f, ey + s * 0.16f, s * 0.03f, s * 0.03f, p)
            fill(p, col("tassel")); c.drawCircle(hd.x, hd.y - s * 0.43f, s * 0.05f, p)
        }
        true
    }
}

// ---- accessories ---------------------------------------------------------------------------------

private fun GenReg.wearDecals() {
    decal(
        ModType.MUSTACHE, "Mustache", "A curly handlebar mustache under the nose, twitching.",
        listOf(size("Mustache size", 0.4f), speed("Twitches", 0, 8, 2)), "Under the nose", listOf(col("color", "Mustache", 0xFF3B2416)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.6f); val s = rad * (0.12f + p("size") * 0.3f)
        val tw = if (sp == 0) 0f else 0.12f * dcBump(fr(sp * t), 0f, 0.2f)
        val path = Path()
        for (side in DC_SIDES) {
            val x = n0.x; val y = n0.y
            path.reset(); path.moveTo(x, y - s * 0.12f)
            path.cubicTo(x + side * s * 0.35f, y - s * (0.35f + tw), x + side * s * 0.7f, y - s * 0.1f, x + side * s * 0.85f, y - s * (0.35f + tw))
            path.cubicTo(x + side * s * 1.05f, y - s * 0.5f, x + side * s * 1.1f, y - s * 0.2f, x + side * s * 0.95f, y - s * 0.12f)
            path.cubicTo(x + side * s * 0.75f, y + s * 0.15f, x + side * s * 0.3f, y + s * 0.2f, x, y + s * 0.02f)
            path.close()
            fill(p, col("color")); c.drawPath(path, p)
        }
        true
    }
    decal(
        ModType.MONOCLE, "Monocle", "A golden monocle over one eye with a little chain, glinting.",
        listOf(size("Size", 0.4f), speed("Glints", 0, 4, 1), lineW(), lineSoft()), "Eye", listOf(col("color", "Rim", 0xFFD4A22B)),
    ) { c, p ->
        val e = anchorAt(0.62f, 0.38f); val s = rad * (0.08f + p("size") * 0.18f); val cc = col("color")
        fill(p, 0x33BFE6FF); c.drawCircle(e.x, e.y, s, p)
        stroke(p, cc, s * 0.14f); c.drawCircle(e.x, e.y, s, p)
        stroke(p, cc, s * 0.05f)
        val ch = Path(); ch.moveTo(e.x + s * 0.7f, e.y + s * 0.7f); ch.quadTo(e.x + s * 1.2f, e.y + s * 2.4f, e.x + s * 0.6f, e.y + s * 3.2f); c.drawPath(ch, p)
        if (sp != 0) {
            val q = fr(sp * t); val gl = dcBump(q, 0f, 0.35f)
            if (gl > 0f) {
                c.save(); val clip = Path(); clip.addCircle(e.x, e.y, s, Path.Direction.CW); c.clipPath(clip)
                stroke(p, fade(-1, 0.8f * gl), s * 0.25f); val gx = e.x - s * 1.5f + q / 0.35f * s * 3f
                c.drawLine(gx - s, e.y + s, gx + s, e.y - s, p); c.restore()
            }
        }
        true
    }
    decal(
        ModType.NERD_GLASSES, "Nerd glasses", "Thick black-rimmed glasses, taped in the middle.",
        listOf(size("Lens size", 0.4f), gapParam(), b("tape", "Tape", true), speed("Pushes up", 0, 4, 0), lineW(), lineSoft()), "Between the eyes",
        listOf(col("color", "Frames", 0xFF141414)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.08f + p("size") * 0.2f); val cc = col("color")
        val dy = if (sp == 0) 0f else -s * 0.15f * dcBump(fr(sp * t), 0f, 0.25f)
        val y = e.y + dy
        for (side in DC_SIDES) {
            val x = e.x + side * g
            fill(p, 0x33D8F0FF); c.drawRoundRect(x - s, y - s * 0.75f, x + s, y + s * 0.75f, s * 0.25f, s * 0.25f, p)
            stroke(p, cc, s * 0.22f); c.drawRoundRect(x - s, y - s * 0.75f, x + s, y + s * 0.75f, s * 0.25f, s * 0.25f, p)
            c.drawLine(x + side * s, y - s * 0.3f, x + side * (s * 1.5f), y - s * 0.4f, p)
        }
        stroke(p, cc, s * 0.18f); c.drawLine(e.x - g + s, y - s * 0.2f, e.x + g - s, y - s * 0.2f, p)
        if (i("tape") == 1) { fill(p, 0xFFF4F1E6.toInt()); c.drawRect(e.x - s * 0.2f, y - s * 0.45f, e.x + s * 0.2f, y + s * 0.05f, p) }
        true
    }
    decal(
        ModType.HEART_GLASSES, "Heart glasses", "Heart-shaped sunglasses, beating with love.",
        listOf(size("Lens size", 0.4f), gapParam(), speed("Beats", 0, 8, 2), lineW(), lineSoft()), "Between the eyes",
        listOf(col("color", "Lenses", 0xFFFF2D6F), col("frame", "Frames", 0xFFFFFFFF)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.07f + p("size") * 0.17f) * (if (sp == 0) 1f else 1f + 0.1f * pulse())
        val path = Path()
        stroke(p, col("frame"), s * 0.15f); c.drawLine(e.x - g + s * 0.6f, e.y - s * 0.3f, e.x + g - s * 0.6f, e.y - s * 0.3f, p)
        for (side in DC_SIDES) {
            val x = e.x + side * g
            heart(path, x, e.y, s)
            fill(p, fade(col("color"), 0.9f)); c.drawPath(path, p)
            stroke(p, col("frame"), s * 0.15f); c.drawPath(path, p)
            fill(p, 0x88FFFFFF.toInt()); c.drawCircle(x - s * 0.45f, e.y - s * 0.35f, s * 0.15f, p)
        }
        true
    }
    decal(
        ModType.GLASSES_3D, "3D glasses", "Retro cardboard 3D glasses with a red and a cyan lens.",
        listOf(size("Lens size", 0.4f), gapParam(), speed("Wobbles", 0, 4, 0), lineW(), lineSoft()), "Between the eyes",
        listOf(col("frame", "Frame", 0xFFF5F5F0), col("l", "Left lens", 0xFFFF2B2B), col("r", "Right lens", 0xFF22D3EE)),
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.08f + p("size") * 0.2f)
        dcTurned(c, dcWob(4f), e.x, e.y) {
            fill(p, col("frame")); c.drawRoundRect(e.x - g - s * 1.3f, e.y - s * 0.9f, e.x + g + s * 1.3f, e.y + s * 0.9f, s * 0.2f, s * 0.2f, p)
            stroke(p, 0x30000000, s * 0.06f); c.drawRoundRect(e.x - g - s * 1.3f, e.y - s * 0.9f, e.x + g + s * 1.3f, e.y + s * 0.9f, s * 0.2f, s * 0.2f, p)
            for (side in DC_SIDES) {
                val x = e.x + side * g
                fill(p, fade(if (side < 0f) col("l") else col("r"), 0.85f))
                c.drawRoundRect(x - s * 0.9f, e.y - s * 0.6f, x + s * 0.9f, e.y + s * 0.6f, s * 0.15f, s * 0.15f, p)
            }
        }
        true
    }
    decal(
        ModType.BOW_TIE, "Bow tie", "A dapper polka-dot bow tie under the chin, wiggling.",
        listOf(size("Tie size", 0.4f), speed("Wiggles", 0, 8, 1), lineW(), lineSoft()), "Neck",
        listOf(col("color", "Tie", 0xFFD7263D), col("dots", "Dots", 0xFFFFFFFF)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.92f); val s = rad * (0.1f + p("size") * 0.25f); val cc = col("color")
        dcTurned(c, dcWob(10f), n0.x, n0.y) {
            val path = Path()
            for (side in DC_SIDES) {
                path.reset(); path.moveTo(n0.x, n0.y)
                path.lineTo(n0.x + side * s, n0.y - s * 0.55f); path.quadTo(n0.x + side * s * 1.15f, n0.y, n0.x + side * s, n0.y + s * 0.55f); path.close()
                fill(p, cc); c.drawPath(path, p)
                fill(p, col("dots"))
                c.drawCircle(n0.x + side * s * 0.6f, n0.y - s * 0.15f, s * 0.08f, p); c.drawCircle(n0.x + side * s * 0.75f, n0.y + s * 0.25f, s * 0.08f, p)
                c.drawCircle(n0.x + side * s * 0.38f, n0.y + s * 0.12f, s * 0.07f, p)
                stroke(p, dcInk(cc), s * 0.05f); c.drawPath(path, p)
            }
            fill(p, dcInk(cc, 0.15f)); c.drawRoundRect(n0.x - s * 0.18f, n0.y - s * 0.25f, n0.x + s * 0.18f, n0.y + s * 0.25f, s * 0.08f, s * 0.08f, p)
        }
        true
    }
    decal(
        ModType.CLOWN_NOSE, "Clown nose", "A shiny red clown nose that squishes like a honk.",
        listOf(size("Nose size", 0.4f), speed("Honks", 0, 8, 2)), "Nose", listOf(col("color", "Nose", 0xFFE8202A)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.5f); val r = rad * (0.05f + p("size") * 0.12f); val cc = col("color")
        val sq = if (sp == 0) 0f else 0.18f * dcBump(fr(sp * t), 0f, 0.2f)
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(n0.x - r * 0.35f, n0.y - r * 0.35f, r * 1.3f, intArrayOf(mix(cc, -1, 0.35f), cc, dcInk(cc, 0.4f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        c.drawOval(n0.x - r * (1f + sq), n0.y - r * (1f - sq), n0.x + r * (1f + sq), n0.y + r * (1f - sq), p); p.shader = null
        fill(p, 0xCCFFFFFF.toInt()); c.drawOval(n0.x - r * 0.55f, n0.y - r * 0.6f, n0.x - r * 0.15f, n0.y - r * 0.35f, p)
        true
    }
    decal(
        ModType.BUBBLE_PIPE, "Bubble pipe", "A pipe in the mouth blowing soap bubbles.",
        listOf(size("Pipe size", 0.4f), n("count", "Bubbles", 1, 8, 4, TrackHint.PLAIN), speed("Rises / loop", 1, 4, 1), seed(), lineW(), lineSoft()), "Mouth",
        listOf(col("color", "Pipe", 0xFF7A4A24)),
    ) { c, p ->
        val m0 = anchorAt(0.55f, 0.72f); val s = rad * (0.1f + p("size") * 0.25f); val cc = col("color")
        stroke(p, cc, s * 0.12f); c.drawLine(m0.x, m0.y, m0.x + s * 0.8f, m0.y + s * 0.2f, p)
        val bx = m0.x + s * 0.95f; val by = m0.y
        fill(p, cc); c.drawRoundRect(bx - s * 0.22f, by - s * 0.15f, bx + s * 0.22f, by + s * 0.35f, s * 0.08f, s * 0.08f, p)
        fill(p, dcInk(cc, 0.5f)); c.drawOval(bx - s * 0.2f, by - s * 0.2f, bx + s * 0.2f, by - s * 0.08f, p)
        for (k in 0 until i("count")) {
            val q = fr(sp * t + hash(k, 1))
            val x = bx + s * 0.2f + q * s * (1.2f + hash(k, 2)) + s * 0.2f * sin(TAU * (2 * q + hash(k, 3)))
            val y = by - s * 0.3f - q * s * 2.5f; val r = s * (0.1f + 0.12f * hash(k, 4)) * dcPop(q, 0.1f)
            val a = 1f - sm(0.75f, 1f, q)
            stroke(p, fade(fromHsv(fr(q + hash(k, 5)), 0.35f, 1f), 0.9f * a), max(1f, r * 0.12f)); c.drawCircle(x, y, r, p)
            fill(p, fade(-1, 0.8f * a)); c.drawCircle(x - r * 0.4f, y - r * 0.4f, r * 0.15f, p)
        }
        true
    }
    decal(
        ModType.GOLD_CHAIN, "Gold chain", "A chunky gold chain with a big medallion, swinging and glinting.",
        listOf(size("Chain size", 0.5f), speed("Swings", 0, 4, 1), lineW(), lineSoft()), "Neck", listOf(col("color", "Gold", 0xFFFFC21A)),
        text = "$",
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.88f); val wd = bounds.width() * (0.18f + p("size") * 0.2f); val cc = col("color")
        val sw = if (sp == 0) 0f else 6f * osc(sp)
        dcTurned(c, sw, n0.x, n0.y - wd * 0.3f) {
            val lr = wd * 0.07f
            for (k in 0..12) {
                val q = k / 12f; val x = n0.x - wd + 2f * wd * q; val y = n0.y - wd * 0.3f + 4f * q * (1f - q) * wd * 0.4f
                stroke(p, cc, lr * 0.45f); c.drawOval(x - lr, y - lr * 0.7f, x + lr, y + lr * 0.7f, p)
            }
            val my = n0.y + wd * 0.35f; val mr = wd * 0.25f
            fill(p, cc); c.drawCircle(n0.x, my, mr, p)
            stroke(p, dcInk(cc, 0.3f), mr * 0.1f); c.drawCircle(n0.x, my, mr * 0.8f, p)
            text(c, p, m.text.ifEmpty { "$" }, n0.x, my, mr * 1.1f, dcInk(cc, 0.35f))
        }
        if (sp != 0) {
            val gl = dcBump(fr(sp * 2 * t), 0f, 0.25f)
            if (gl > 0f) { fill(p, fade(-1, gl)); val st = Path(); star(st, n0.x + wd * 0.18f, n0.y + wd * 0.2f, wd * 0.15f * gl, 4, 0.2f); c.drawPath(st, p) }
        }
        true
    }
    decal(
        ModType.EYE_PATCH, "Eye patch", "A black pirate eye patch with its strap. Arr!",
        listOf(size("Patch size", 0.4f), b("left", "Left eye", false), lineW(), lineSoft()), "Eye", listOf(col("color", "Patch", 0xFF141414)),
    ) { c, p ->
        val left = i("left") == 1
        val e = anchorAt(if (left) 0.38f else 0.62f, 0.38f); val s = rad * (0.08f + p("size") * 0.18f); val cc = col("color")
        stroke(p, cc, s * 0.12f)
        c.drawLine(bounds.left + bounds.width() * 0.05f, e.y - s * 1.6f, bounds.right - bounds.width() * 0.05f, e.y + s * 0.3f * (if (left) -1f else 1f) - s * 0.6f, p)
        val path = Path(); path.moveTo(e.x - s, e.y - s * 0.5f); path.quadTo(e.x, e.y - s * 0.75f, e.x + s, e.y - s * 0.5f)
        path.quadTo(e.x + s * 0.9f, e.y + s, e.x, e.y + s * 0.95f); path.quadTo(e.x - s * 0.9f, e.y + s, e.x - s, e.y - s * 0.5f); path.close()
        fill(p, cc); c.drawPath(path, p)
        stroke(p, 0x30FFFFFF, s * 0.06f); c.drawPath(path, p)
        true
    }
    decal(
        ModType.FACE_MASK, "Face mask", "A pleated face mask over the nose and mouth.",
        listOf(size("Mask size", 0.5f), speed("Breaths", 0, 4, 1), lineW(), lineSoft()), "Mouth", listOf(col("color", "Mask", 0xFFA8D8F0)),
    ) { c, p ->
        val m0 = anchorAt(0.5f, 0.65f); val s = rad * (0.25f + p("size") * 0.4f) * (if (sp == 0) 1f else 1f + 0.03f * osc(sp)); val cc = col("color")
        stroke(p, -1, s * 0.04f)
        c.drawLine(m0.x - s * 0.7f, m0.y - s * 0.2f, m0.x - s * 1.05f, m0.y - s * 0.45f, p); c.drawLine(m0.x + s * 0.7f, m0.y - s * 0.2f, m0.x + s * 1.05f, m0.y - s * 0.45f, p)
        c.drawLine(m0.x - s * 0.7f, m0.y + s * 0.2f, m0.x - s * 1.05f, m0.y - s * 0.3f, p); c.drawLine(m0.x + s * 0.7f, m0.y + s * 0.2f, m0.x + s * 1.05f, m0.y - s * 0.3f, p)
        val path = Path(); path.moveTo(m0.x - s * 0.7f, m0.y - s * 0.3f); path.quadTo(m0.x, m0.y - s * 0.5f, m0.x + s * 0.7f, m0.y - s * 0.3f)
        path.lineTo(m0.x + s * 0.7f, m0.y + s * 0.25f); path.quadTo(m0.x, m0.y + s * 0.6f, m0.x - s * 0.7f, m0.y + s * 0.25f); path.close()
        fill(p, cc); c.drawPath(path, p)
        stroke(p, dcInk(cc, 0.2f), s * 0.025f)
        for (k in -1..1) c.drawLine(m0.x - s * 0.65f, m0.y + k * s * 0.15f, m0.x + s * 0.65f, m0.y + k * s * 0.15f, p)
        c.drawPath(path, p)
        true
    }
    decal(
        ModType.PACIFIER, "Pacifier", "A baby pacifier in the mouth, bobbing as it's sucked.",
        listOf(size("Size", 0.4f), speed("Sucks", 0, 8, 3), lineW(), lineSoft()), "Mouth",
        listOf(col("color", "Shield", 0xFF7EC8F5), col("ring", "Ring", 0xFFFF9EC7)),
    ) { c, p ->
        val m0 = anchorAt(0.5f, 0.72f); val s = rad * (0.08f + p("size") * 0.2f)
        val dz = if (sp == 0) 1f else 1f + 0.08f * osc(sp)
        dcScaled(c, dz, dz, m0.x, m0.y) {
            fill(p, col("color")); c.drawOval(m0.x - s, m0.y - s * 0.55f, m0.x + s, m0.y + s * 0.55f, p)
            stroke(p, dcInk(col("color"), 0.25f), s * 0.06f); c.drawOval(m0.x - s, m0.y - s * 0.55f, m0.x + s, m0.y + s * 0.55f, p)
            fill(p, -1); c.drawCircle(m0.x, m0.y, s * 0.2f, p)
            stroke(p, col("ring"), s * 0.16f); c.drawCircle(m0.x, m0.y + s * 0.65f, s * 0.42f, p)
        }
        true
    }
}

// ---- around & floating ---------------------------------------------------------------------------

private fun GenReg.aroundDecals() {
    decal(
        ModType.ORBIT_PLANETS, "Orbiting planets", "Tiny planets (one with a ring) orbiting around the head.",
        listOf(n("count", "Planets", 1, 6, 3, TrackHint.PLAIN), size("Orbit", 0.5f), speed("Laps", 1, 4, 1), seed(), lineW(), lineSoft()), "Head",
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.2f); val r0 = rad * (0.4f + p("size") * 0.6f); val np = i("count")
        for (k in 0 until np) {
            val a = TAU * (sp * t + k / np.toFloat())
            val x = hd.x + cos(a) * r0; val y = hd.y + sin(a) * r0 * 0.3f
            val pr = u * (0.018f + 0.015f * hash(k, 1)) * (0.8f + 0.2f * sin(a))
            val cc = fromHsv(hash(k, 2), 0.55f, 0.95f)
            if (k % 3 == 0) { stroke(p, fade(mix(cc, -1, 0.4f), 0.9f), pr * 0.25f); c.drawOval(x - pr * 1.8f, y - pr * 0.5f, x + pr * 1.8f, y + pr * 0.5f, p) }
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(x - pr * 0.4f, y - pr * 0.4f, pr * 1.5f, intArrayOf(mix(cc, -1, 0.4f), cc, dcInk(cc, 0.5f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(x, y, pr, p); p.shader = null
        }
        true
    }
    decal(
        ModType.FAIRY_DUST, "Fairy dust", "Twinkling magic sparkles drifting down around the element.",
        listOf(n("count", "Sparkles", 4, 30, 14, TrackHint.PLAIN), speed("Falls / loop", 1, 4, 1), seed()), "Where it falls from",
        listOf(col("color", "Sparkles", 0xFFFFE9A8)),
    ) { c, p ->
        val top = anchorAt(0.5f, 0f); val st = Path(); val cc = col("color")
        for (k in 0 until i("count")) {
            val q = fr(sp * t + hash(k, 1))
            val x = top.x + (hash(k, 2) - 0.5f) * bounds.width() * 1.2f + u * 0.02f * sin(TAU * (2 * q + hash(k, 3)))
            val y = top.y - bounds.height() * 0.1f + q * bounds.height() * 1.1f
            val tw = 0.5f + 0.5f * sin(TAU * (4 * q + hash(k, 4)))
            val r = u * (0.008f + 0.012f * hash(k, 5)) * tw
            fill(p, fade(mix(cc, fromHsv(hash(k, 6), 0.5f, 1f), 0.4f), dcLife(q, 0.1f, 0.3f)))
            star(st, x, y, r, 4, 0.3f); c.drawPath(st, p)
        }
        true
    }
    decal(
        ModType.FLOWER_POPS, "Flower pops", "Little flowers popping up around the element and fading.",
        listOf(n("count", "Flowers", 2, 12, 6, TrackHint.PLAIN), size("Size", 0.4f), speed("Pops / loop", 1, 4, 1), seed()), null,
    ) { c, p ->
        val s0 = u * (0.03f + p("size") * 0.06f)
        for (k in 0 until i("count")) {
            val q = fr(sp * t + hash(k, 1)); val sc = dcPop(q, 0.2f) * (1f - sm(0.7f, 1f, q))
            if (sc <= 0.01f) continue
            val a = TAU * hash(k, 2); val rr = 0.55f + 0.15f * hash(k, 3)
            val x = bounds.centerX() + cos(a) * bounds.width() * rr; val y = bounds.centerY() + sin(a) * bounds.height() * rr
            dcFlower(c, p, x, y, s0 * sc, fromHsv(hash(k, 4), 0.45f, 1f), 0xFFFFD23F.toInt(), q * PIF)
        }
        true
    }
    decal(
        ModType.MOTION_LINES, "Motion lines", "Cartoon whoosh lines trailing behind the element.",
        listOf(ang("angle", "Direction", 180f), n("count", "Lines", 2, 8, 4, TrackHint.PLAIN), speed("Flickers", 0, 12, 4), seed(), lineW(), lineSoft()), null,
        listOf(col("color", "Lines", 0xFF2A2A2A)),
    ) { c, p ->
        val an = Math.toRadians(p("angle").toDouble()).toFloat(); val dx = cos(an); val dy = sin(an)
        val nl = i("count"); val r0 = rad * 0.9f
        for (k in 0 until nl) {
            val off = (k - (nl - 1) / 2f) / max(1f, (nl - 1) / 2f) * rad * 0.6f
            val jit = if (sp == 0) 0f else hash(k, step(sp * 2) + 1)
            val st = r0 + rad * 0.1f * jit; val len = rad * (0.35f + 0.35f * hash(k, 3)) * (if (sp == 0) 1f else 0.7f + 0.3f * jit)
            val bx = bounds.centerX() + dx * st - dy * off; val by = bounds.centerY() + dy * st + dx * off
            stroke(p, fade(col("color"), 0.85f), u * 0.007f); c.drawLine(bx, by, bx + dx * len, by + dy * len, p)
        }
        true
    }
    decal(
        ModType.IMPACT_STARS, "Impact stars", "A comic hit: little stars and lines bursting from a spot.",
        listOf(size("Burst size", 0.4f), speed("Hits / loop", 1, 6, 2), lineW(), lineSoft()), "Hit spot",
        listOf(col("color", "Stars", 0xFFFFD23F)),
    ) { c, p ->
        val hp = anchorAt(0.8f, 0.2f); val s = rad * (0.15f + p("size") * 0.35f); val q = fr(sp * t)
        val k0 = easeOutBack(cl(q / 0.3f)); val a = 1f - sm(0.6f, 1f, q)
        val st = Path()
        stroke(p, fade(DC_BLACK, a), s * 0.04f)
        for (j in 0 until 8) { val an = TAU * j / 8f; c.drawLine(hp.x + cos(an) * s * 0.3f * k0, hp.y + sin(an) * s * 0.3f * k0, hp.x + cos(an) * s * 0.65f * k0, hp.y + sin(an) * s * 0.65f * k0, p) }
        for (j in 0 until 4) {
            val an = TAU * (j / 4f + 0.125f); val x = hp.x + cos(an) * s * 0.8f * k0; val y = hp.y + sin(an) * s * 0.8f * k0
            star(st, x, y, s * 0.18f * k0, 5, 0.45f, q * TAU / 5f * 2f)
            fill(p, fade(col("color"), a)); c.drawPath(st, p)
            stroke(p, fade(DC_BLACK, a), s * 0.025f); c.drawPath(st, p)
        }
        true
    }
    decal(
        ModType.SWEAT_SPLASH, "Nervous sweat", "Sweat droplets flying off the head on both sides.",
        listOf(n("count", "Drops", 2, 10, 4, TrackHint.PLAIN), speed("Splashes", 1, 6, 2), seed()), "Head",
        listOf(col("color", "Drops", 0xFF8FD8FF)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.15f); val path = Path(); val cc = col("color"); val nd = i("count")
        for (k in 0 until nd) {
            val side = if (k % 2 == 0) -1f else 1f
            val q = fr(sp * t + hash(k, 1) * 0.3f)
            val an = -PIF / 2f + side * (0.5f + 0.6f * hash(k, 2))
            val d = rad * (0.4f + 0.6f * q)
            val x = hd.x + cos(an) * d; val y = hd.y + sin(an) * d + q * q * rad * 0.3f
            val s = u * 0.014f * (1f - 0.4f * q)
            dcTurned(c, Math.toDegrees((an + PIF / 2f).toDouble()).toFloat(), x, y) {
                dcDrop(path, x, y, s); fill(p, fade(cc, 1f - sm(0.6f, 1f, q))); c.drawPath(path, p)
            }
        }
        true
    }
    decal(
        ModType.QUESTION_MARKS, "Question marks", "Confused? Question marks popping up above the head.",
        listOf(n("count", "Marks", 1, 5, 3, TrackHint.PLAIN), size("Size", 0.4f), speed("Pops / loop", 1, 4, 1), seed()), "Head top",
        listOf(col("color", "Marks", 0xFF3D7BFF)), text = "?",
    ) { c, p ->
        val hd = anchorAt(0.5f, 0f); val s = rad * (0.15f + p("size") * 0.3f); val nq = i("count"); val sym = m.text.ifEmpty { "?" }
        for (k in 0 until nq) {
            val q = fr(sp * t + k / nq.toFloat())
            val sc = dcPop(q, 0.15f); val a = 1f - sm(0.7f, 1f, q)
            val x = hd.x + (k - (nq - 1) / 2f) * s * 0.9f; val y = hd.y - s * 0.6f - q * s * 0.5f
            dcTurned(c, (k - (nq - 1) / 2f) * 15f + dcWob(8f, sp, k * 0.3f), x, y) {
                text(c, p, sym, x, y, s * (0.8f + 0.3f * hash(k, 1)) * sc, fade(col("color"), a), fade(-1, a))
            }
        }
        true
    }
    decal(
        ModType.LOVE_LETTERS, "Love letters", "Envelopes sealed with a heart floating up and swaying.",
        listOf(n("count", "Letters", 1, 6, 3, TrackHint.PLAIN), size("Size", 0.4f), speed("Rises / loop", 1, 4, 1), seed(), lineW(), lineSoft()), "Where they start",
        listOf(col("color", "Envelope", 0xFFFFF4F7), col("heart", "Heart", 0xFFFF2D55)),
    ) { c, p ->
        val src = anchorAt(0.5f, 0.3f); val s = rad * (0.08f + p("size") * 0.15f); val path = Path()
        for (k in 0 until i("count")) {
            val q = fr(sp * t + hash(k, 1))
            val x = src.x + (hash(k, 2) - 0.5f) * rad * 1.4f + s * 0.8f * sin(TAU * (q + hash(k, 3)))
            val y = src.y - q * rad * 1.1f; val a = dcLife(q, 0.1f, 0.3f)
            dcTurned(c, 15f * sin(TAU * (q + hash(k, 4))), x, y) {
                fill(p, fade(col("color"), a)); c.drawRect(x - s, y - s * 0.65f, x + s, y + s * 0.65f, p)
                stroke(p, fade(0xFFE07A90.toInt(), a), s * 0.07f); c.drawRect(x - s, y - s * 0.65f, x + s, y + s * 0.65f, p)
                c.drawLine(x - s, y - s * 0.65f, x, y + s * 0.1f, p); c.drawLine(x + s, y - s * 0.65f, x, y + s * 0.1f, p)
                heart(path, x, y + s * 0.05f, s * 0.3f); fill(p, fade(col("heart"), a)); c.drawPath(path, p)
            }
        }
        true
    }
    decal(
        ModType.LEAF_SWIRL, "Leaf swirl", "Leaves swirling around the element in the wind.",
        listOf(n("count", "Leaves", 3, 16, 8, TrackHint.PLAIN), size("Swirl size", 0.5f), speed("Laps", 1, 4, 1), seed(), lineW(), lineSoft()), "Center",
        listOf(col("a", "Leaves", 0xFF6CC04A), col("b", "Leaves 2", 0xFFF2A33A)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val r0 = rad * (0.7f + p("size") * 0.6f); val nl = i("count")
        for (k in 0 until nl) {
            val a = TAU * (sp * t + k / nl.toFloat()); val rr = r0 * (0.85f + 0.3f * hash(k, 1))
            val x = ce.x + cos(a) * rr; val y = ce.y + sin(a) * rr * 0.45f + rad * 0.15f * sin(2f * a + k)
            val ls = u * (0.015f + 0.01f * hash(k, 2))
            dcTurned(c, Math.toDegrees(a.toDouble()).toFloat() * 2f + 90f * hash(k, 3), x, y) {
                val cc = if (k % 2 == 0) col("a") else col("b")
                val path = Path(); path.moveTo(x - ls * 1.6f, y); path.quadTo(x, y - ls, x + ls * 1.6f, y); path.quadTo(x, y + ls, x - ls * 1.6f, y); path.close()
                fill(p, cc); c.drawPath(path, p)
                stroke(p, dcInk(cc, 0.35f), ls * 0.12f); c.drawLine(x - ls * 1.5f, y, x + ls * 1.4f, y, p)
            }
        }
        true
    }
    decal(
        ModType.SNOWFLAKE_RING, "Snowflake ring", "A ring of snowflakes circling the element, slowly turning.",
        listOf(n("count", "Flakes", 3, 14, 7, TrackHint.PLAIN), size("Ring size", 0.5f), speed("Laps", 1, 4, 1), lineW(), lineSoft()), "Center",
        listOf(col("color", "Flakes", 0xFFDDF3FF)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val r0 = rad * (0.7f + p("size") * 0.6f); val nf = i("count"); val cc = col("color")
        for (k in 0 until nf) {
            val a = TAU * (sp * t + k / nf.toFloat()); val x = ce.x + cos(a) * r0; val y = ce.y + sin(a) * r0 * 0.4f
            val fs = u * (0.018f + 0.006f * (1f + sin(a)))
            stroke(p, fade(0xFF5A8FB8.toInt(), 0.5f), fs * 0.3f)
            for (pass in 0..1) {
                if (pass == 1) stroke(p, cc, fs * 0.14f)
                for (j in 0 until 6) {
                    val b = TAU * j / 6f + a; val ex = x + cos(b) * fs; val ey = y + sin(b) * fs
                    c.drawLine(x, y, ex, ey, p)
                    val mx = x + cos(b) * fs * 0.6f; val my = y + sin(b) * fs * 0.6f
                    c.drawLine(mx, my, mx + cos(b + 0.7f) * fs * 0.3f, my + sin(b + 0.7f) * fs * 0.3f, p)
                    c.drawLine(mx, my, mx + cos(b - 0.7f) * fs * 0.3f, my + sin(b - 0.7f) * fs * 0.3f, p)
                }
            }
        }
        true
    }
    decal(
        ModType.LIGHT_ORBS, "Light orbs", "Soft glowing orbs circling the element.",
        listOf(n("count", "Orbs", 1, 10, 4, TrackHint.PLAIN), size("Orbit", 0.5f), speed("Laps", 1, 4, 1), seed()), "Center",
        listOf(col("color", "Light", 0xFF9FE8FF)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val r0 = rad * (0.6f + p("size") * 0.7f); val no = i("count")
        for (k in 0 until no) {
            val a = TAU * (sp * t * (if (k % 2 == 0) 1 else -1) + k / no.toFloat())
            val x = ce.x + cos(a) * r0 * (0.9f + 0.2f * hash(k, 1)); val y = ce.y + sin(a) * r0 * 0.5f + rad * 0.2f * sin(TAU * (sp * t + hash(k, 2)))
            val r = u * (0.03f + 0.02f * hash(k, 3)); val cc = mix(col("color"), fromHsv(hash(k, 4), 0.5f, 1f), 0.3f)
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(x, y, r, intArrayOf(fade(-1, 0.95f), fade(cc, 0.6f), fade(cc, 0f)), floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, p); p.shader = null
        }
        true
    }
    decal(
        ModType.LUCKY_CLOVERS, "Lucky clovers", "Four-leaf clovers floating up and spinning. Good luck!",
        listOf(n("count", "Clovers", 1, 10, 4, TrackHint.PLAIN), size("Size", 0.4f), speed("Rises / loop", 1, 4, 1), seed(), lineW(), lineSoft()), "Where they start",
        listOf(col("color", "Clovers", 0xFF2FB34A)),
    ) { c, p ->
        val src = anchorAt(0.5f, 0.7f); val s0 = u * (0.02f + p("size") * 0.04f); val path = Path(); val cc = col("color")
        for (k in 0 until i("count")) {
            val q = fr(sp * t + hash(k, 1)); val a = dcLife(q, 0.15f, 0.3f)
            val x = src.x + (hash(k, 2) - 0.5f) * rad * 1.8f + s0 * sin(TAU * (q + hash(k, 3)))
            val y = src.y - q * rad * 1.3f
            dcTurned(c, 360f * q * (if (k % 2 == 0) 1f else -1f), x, y) {
                for (j in 0 until 4) {
                    dcTurned(c, 90f * j, x, y) { heart(path, x, y - s0 * 0.55f, s0 * 0.5f); fill(p, fade(cc, a)); c.drawPath(path, p) }
                }
                stroke(p, fade(dcInk(cc, 0.3f), a), s0 * 0.15f); c.drawLine(x, y, x + s0 * 0.4f, y + s0 * 0.9f, p)
            }
        }
        true
    }
    decal(
        ModType.SPOOKY_BATS, "Spooky bats", "Little bats flapping in loops around the head.",
        listOf(n("count", "Bats", 1, 8, 3, TrackHint.PLAIN), size("Size", 0.4f), speed("Laps", 1, 4, 1), seed()), "Head",
        listOf(col("color", "Bats", 0xFF221A2E)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.15f); val r0 = rad * 0.7f; val s = u * (0.02f + p("size") * 0.035f); val cc = col("color")
        for (k in 0 until i("count")) {
            val a = TAU * (sp * t + hash(k, 1))
            val x = hd.x + cos(a) * r0 * (1f + 0.2f * sin(2f * a)); val y = hd.y - r0 * 0.3f + sin(2f * a) * r0 * 0.3f
            val flap = sin(TAU * (8 * sp * t + hash(k, 2)))
            val path = Path()
            for (side in DC_SIDES) {
                path.reset(); path.moveTo(x, y)
                path.quadTo(x + side * s, y - s * (0.6f + 0.6f * flap), x + side * s * 2f, y - s * 0.3f * flap)
                path.quadTo(x + side * s * 1.4f, y + s * 0.1f, x + side * s * 1.2f, y + s * 0.4f)
                path.quadTo(x + side * s * 0.8f, y + s * 0.1f, x, y + s * 0.3f); path.close()
                fill(p, cc); c.drawPath(path, p)
            }
            fill(p, cc); c.drawOval(x - s * 0.35f, y - s * 0.3f, x + s * 0.35f, y + s * 0.45f, p)
            fill(p, 0xFFFF4D4D.toInt()); c.drawCircle(x - s * 0.12f, y, s * 0.06f, p); c.drawCircle(x + s * 0.12f, y, s * 0.06f, p)
        }
        true
    }
    decal(
        ModType.MINI_GHOSTS, "Mini ghosts", "Small friendly ghosts floating around, bobbing and fading.",
        listOf(n("count", "Ghosts", 1, 6, 3, TrackHint.PLAIN), size("Size", 0.4f), speed("Laps", 1, 4, 1), seed(), lineW(), lineSoft()), "Center",
        listOf(col("color", "Ghosts", 0xFFF4F7FF)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.4f); val r0 = rad * 0.85f; val s = u * (0.025f + p("size") * 0.04f); val cc = col("color"); val ng = i("count")
        for (k in 0 until ng) {
            val a = TAU * (sp * t + k / ng.toFloat())
            val x = ce.x + cos(a) * r0; val y = ce.y + sin(a) * r0 * 0.35f + s * 0.4f * sin(TAU * (3 * sp * t + hash(k, 1)))
            val al = 0.55f + 0.4f * (0.5f + 0.5f * sin(a))
            val path = Path(); path.moveTo(x - s, y + s)
            path.lineTo(x - s, y); path.cubicTo(x - s, y - s * 1.4f, x + s, y - s * 1.4f, x + s, y); path.lineTo(x + s, y + s)
            for (j in 0 until 3) { val x0 = x + s - j * s * 2f / 3f; path.quadTo(x0 - s / 6f, y + s * 0.65f, x0 - s / 3f, y + s); path.quadTo(x0 - s / 2f, y + s * 1.3f, x0 - s * 2f / 3f, y + s) }
            path.close()
            fill(p, fade(cc, al)); c.drawPath(path, p)
            stroke(p, fade(0xFF8A93B8.toInt(), al), s * 0.08f); c.drawPath(path, p)
            fill(p, fade(0xFF26263A.toInt(), al)); c.drawCircle(x - s * 0.35f, y - s * 0.2f, s * 0.14f, p); c.drawCircle(x + s * 0.35f, y - s * 0.2f, s * 0.14f, p)
            c.drawOval(x - s * 0.12f, y + s * 0.1f, x + s * 0.12f, y + s * 0.4f, p)
        }
        true
    }
}
