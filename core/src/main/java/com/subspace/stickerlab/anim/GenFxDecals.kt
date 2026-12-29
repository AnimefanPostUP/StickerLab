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
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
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

val DC_BLACK = 0xFF000000.toInt()
val DC_SIDES = floatArrayOf(-1f, 1f)

/**
 * Registers a decal: drawn over the element ([ModBlend.OVER]), not clipped to it unless [clip].
 * With [lean] (a spot of the element's bounds) it also gets a "Tilt" setting that turns the whole
 * drawing around that spot (or the anchor), to match a tilted head.
 */
fun GenReg.decal(
    type: EffectType, label: String, description: String, params: List<ParamSpec>, anchor: String?,
    colors: List<ColorSpec> = emptyList(), text: String? = null, clip: Boolean = false,
    lean: Pair<Float, Float>? = null, f: Gx.(c: Canvas, p: Paint) -> Boolean,
) {
    if (lean == null) {
        fx(type, label, EffectGroup.REACTION, description, params, draw(f), colors, ModBlend.OVER, clip, anchor, text)
        return
    }
    // before the two line settings, which stay last
    val k = params.indexOfFirst { it.key == "lineW" }.let { if (it < 0) params.size else it }
    val all = params.subList(0, k) + ang("tilt", "Tilt", 0f) + params.subList(k, params.size)
    val turned = draw { c, p ->
        val deg = p("tilt")
        if (deg == 0f) f(c, p) else {
            val o = anchorAt(lean.first, lean.second)
            c.save(); c.rotate(deg, o.x, o.y)
            val drawn = f(c, p)
            c.restore(); drawn
        }
    }
    fx(type, label, EffectGroup.REACTION, description, all, turned, colors, ModBlend.OVER, clip, anchor, text)
}

/** A factor on one of a decal's own measures (1 = as made). */
fun GenReg.scl(key: String, label: String, max: Float = 2.5f, min: Float = 0.25f) = f(key, label, min, max, 1f, TrackHint.WIDTH, "×%.2f")

/** Which of the two eyes (or sides) are drawn. */
fun GenReg.eyesParam(label: String = "Eyes", def: Int = 0) = ch("eyes", label, def, "Both", "Left", "Right")

private val DC_LEFT = floatArrayOf(-1f)
private val DC_RIGHT = floatArrayOf(1f)

/** The sides (−1 left, 1 right) the "eyes" setting asks for. */
fun Gx.dcEyes(): FloatArray = when (i("eyes")) { 1 -> DC_LEFT; 2 -> DC_RIGHT; else -> DC_SIDES }

/** Another outline for a small mark: 1 star, 2 heart, 3 dot, 4 diamond (0 is each effect's own). */
fun Gx.dcMark(path: Path, kind: Int, x: Float, y: Float, r: Float, turn: Float = 0f) {
    when (kind) {
        1 -> star(path, x, y, r, 5, 0.48f, turn)
        2 -> heart(path, x, y, r * 0.85f)
        3 -> { path.reset(); path.addCircle(x, y, r * 0.7f, Path.Direction.CW) }
        else -> { path.reset(); path.moveTo(x, y - r); path.lineTo(x + r * 0.65f, y); path.lineTo(x, y + r); path.lineTo(x - r * 0.65f, y); path.close() }
    }
}

/** The settings of things circling the element: how high the orbit is, its tilt and the way round. */
fun GenReg.orbitParams() = listOf(f("flat", "Orbit height", 0f, 3f, 1f, TrackHint.HEIGHT, "×%.2f"), ang("tilt", "Orbit tilt", 0f), b("rev", "Other way round", false))

/** The place ([ox], [oy]) away from ([cx0], [cy0]), turned by the orbit's tilt: x, y into [o]. */
fun Gx.dcTilted(o: FloatArray, cx0: Float, cy0: Float, ox: Float, oy: Float) {
    val deg = p("tilt")
    if (deg == 0f) { o[0] = cx0 + ox; o[1] = cy0 + oy; return }
    val a = Math.toRadians(deg.toDouble()).toFloat(); val ca = cos(a); val sa = sin(a)
    o[0] = cx0 + ox * ca - oy * sa; o[1] = cy0 + ox * sa + oy * ca
}

/** A darker shade of [c] for outlines. */
fun Gx.dcInk(c: Int, k: Float = 0.45f) = mix(c, DC_BLACK, k)

/** The eye / cheek distance from the middle (the "gap" setting). */
fun Gx.dcGap() = bounds.width() * (0.1f + p("gap") * 0.3f)

/** [amp] × a wobble of [k] swings per loop (0 when [k] is 0). */
fun Gx.dcWob(amp: Float, k: Int = sp, ph: Float = 0f) = if (k == 0) 0f else amp * osc(k, ph)

/** Grows in with an overshoot over the first [d] of [q], then stays at 1. */
fun Gx.dcPop(q: Float, d: Float = 0.15f) = if (q >= d) 1f else easeOutBack(q / d)

/** Fades in over the first [inn] of [q] and out over the last [out]. */
fun Gx.dcLife(q: Float, inn: Float = 0.1f, out: Float = 0.25f) = sm(0f, inn, q) * (1f - sm(1f - out, 1f, q))

/** 0 outside [lo]..[hi], a sine hump inside. */
fun dcBump(x: Float, lo: Float, hi: Float): Float = if (x <= lo || x >= hi) 0f else sin(PIF * (x - lo) / (hi - lo))

/** Runs [body] with the canvas turned by [deg] degrees around ([x], [y]). */
inline fun dcTurned(c: Canvas, deg: Float, x: Float, y: Float, body: () -> Unit) {
    c.save(); c.rotate(deg, x, y); body(); c.restore()
}

/** Runs [body] with the canvas scaled by [sx], [sy] around ([x], [y]). */
inline fun dcScaled(c: Canvas, sx: Float, sy: Float, x: Float, y: Float, body: () -> Unit) {
    c.save(); c.scale(sx, sy, x, y); body(); c.restore()
}

/** A drop (point up) centered at ([x], [y]), [s] wide. */
fun dcDrop(path: Path, x: Float, y: Float, s: Float) {
    path.reset()
    path.moveTo(x, y - s * 1.4f)
    path.cubicTo(x + s * 0.2f, y - s * 0.8f, x + s, y - s * 0.2f, x + s, y + s * 0.25f)
    path.cubicTo(x + s, y + s * 0.85f, x + s * 0.55f, y + s * 1.1f, x, y + s * 1.1f)
    path.cubicTo(x - s * 0.55f, y + s * 1.1f, x - s, y + s * 0.85f, x - s, y + s * 0.25f)
    path.cubicTo(x - s, y - s * 0.2f, x - s * 0.2f, y - s * 0.8f, x, y - s * 1.4f)
    path.close()
}

/** A rounded bubble ([r]) with a tail to ([tx], [ty]). */
fun dcBubble(path: Path, r: RectF, tx: Float, ty: Float) {
    path.reset()
    val rr = min(r.width(), r.height()) * 0.45f
    path.addRoundRect(r, rr, rr, Path.Direction.CW)
    val bx = r.centerX() + (tx - r.centerX()) * 0.3f; val tw = r.width() * 0.1f
    val tail = Path(); tail.moveTo(bx - tw, r.bottom - 1f); tail.lineTo(tx, ty); tail.lineTo(bx + tw, r.bottom - 1f); tail.close()
    path.op(tail, Path.Op.UNION)
}

/** The width of [s] in bold at [size]. */
fun dcTextW(p: Paint, s: String, size: Float): Float {
    p.reset(); p.textSize = size; p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    return p.measureText(s)
}

/** The text size that fits [s] into [maxW] px wide, at most [maxH]. */
fun dcFit(p: Paint, s: String, maxW: Float, maxH: Float): Float = min(maxH, maxW * 100f / max(1f, dcTextW(p, s, 100f)))

/** A five-petal flower at ([x], [y]), [s] across. */
fun Gx.dcFlower(c: Canvas, p: Paint, x: Float, y: Float, s: Float, petal: Int, mid: Int, turn: Float = 0f) {
    fill(p, petal)
    for (k in 0 until 5) {
        val a = turn + TAU * k / 5f
        c.drawCircle(x + cos(a) * s * 0.32f, y + sin(a) * s * 0.32f, s * 0.24f, p)
    }
    fill(p, mid); c.drawCircle(x, y, s * 0.17f, p)
}

/** The decals of the sixth set (with [decalFx2]). */
fun GenReg.decalFx() {
    faceDecals(); headDecals(); wearDecals(); aroundDecals()
}

fun GenReg.hatParams(label: String = "Hat size", tilt: Float = 0f, def: Float = 0.4f): List<ParamSpec> =
    listOf(size(label, def), ang("tilt", "Tilt", tilt), speed("Wobbles", 0, 8, 1))

fun GenReg.gapParam(def: Float = 0.45f, label: String = "Eye distance") = f("gap", label, 0f, 1f, def, TrackHint.WIDTH)

// ---- face & eyes ---------------------------------------------------------------------------------

private fun GenReg.faceDecals() {
    decal(
        EffectType.BLUSH, "Blush", "Rosy cheeks with little shy lines, glowing softly.",
        listOf(size("Blush size", 0.4f), gapParam(0.5f, "Cheek distance"), speed("Pulses", 0, 4, 1), ch("marks", "Marks", 0, "Shy lines", "None", "Hearts", "Stars"), lineW(), lineSoft()),
        "Between the cheeks", listOf(col("color", "Blush", 0xFFFF7A9A)), lean = 0.5f to 0.55f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.55f); val s = rad * (0.08f + p("size") * 0.2f); val g = dcGap(); val cc = col("color")
        val a = if (sp == 0) 1f else 0.7f + 0.3f * pulse()
        for (side in DC_SIDES) {
            val x = e.x + side * g
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(x, e.y, s * 1.3f, intArrayOf(fade(cc, 0.8f * a), fade(cc, 0f)), null, Shader.TileMode.CLAMP)
            c.drawOval(x - s * 1.3f, e.y - s * 0.8f, x + s * 1.3f, e.y + s * 0.8f, p); p.shader = null
            val marks = i("marks")
            if (marks == 0) {
                stroke(p, fade(dcInk(cc, 0.25f), a), s * 0.1f)
                for (k in -1..1) c.drawLine(x + k * s * 0.4f - s * 0.1f, e.y + s * 0.22f, x + k * s * 0.4f + s * 0.1f, e.y - s * 0.22f, p)
            } else if (marks > 1) {
                val path = Path(); fill(p, fade(dcInk(cc, 0.25f), a))
                for (k in -1..1) { dcMark(path, if (marks == 2) 2 else 1, x + k * s * 0.5f, e.y, s * 0.22f); c.drawPath(path, p) }
            }
        }
        true
    }
    decal(
        EffectType.SWEAT_DROP, "Sweat drop", "A big anime sweat drop sliding down beside the head.",
        listOf(size("Drop size", 0.4f), speed("Slides", 0, 4, 1), n("count", "Drops", 1, 4, 1, TrackHint.PLAIN), lineW(), lineSoft()), "Side of the head", listOf(col("color", "Drop", 0xFF8FD8FF)), lean = 0.85f to 0.15f,
    ) { c, p ->
        val hd = anchorAt(0.85f, 0.15f); val s = rad * (0.07f + p("size") * 0.16f); val cc = col("color")
        val nd = i("count").coerceAtLeast(1)
        for (k in nd - 1 downTo 0) {
            // further drops are smaller, to the side and behind in time
            val sk = if (k == 0) s else s * (1f - 0.15f * k)
            val x = hd.x + k * s * 1.7f
            val q = if (sp == 0) 0.4f else fr(sp * t + k / nd.toFloat())
            val a = if (sp == 0) 1f else dcLife(q, 0.15f, 0.25f)
            val y = hd.y + q * sk * 1.5f + k * s * 0.9f
            val path = Path(); dcDrop(path, x, y, sk)
            fill(p, fade(cc, a)); c.drawPath(path, p)
            stroke(p, fade(dcInk(cc, 0.35f), a), sk * 0.12f); c.drawPath(path, p)
            fill(p, fade(-1, 0.85f * a)); c.drawOval(x - sk * 0.55f, y - sk * 0.1f, x - sk * 0.25f, y + sk * 0.5f, p)
        }
        true
    }
    decal(
        EffectType.GOOGLY_EYES, "Googly eyes", "Big googly eyes over the eyes, the pupils rattling around.",
        listOf(size("Eye size", 0.4f), gapParam(), speed("Rattles", 0, 8, 3), seed(), eyesParam(), scl("pupil", "Pupil size", 1.6f, 0.4f), lineW(), lineSoft()), "Between the eyes",
        listOf(col("white", "Eyes", 0xFFFFFFFF), col("ink", "Pupils", 0xFF000000)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val s = rad * (0.09f + p("size") * 0.2f); val g = dcGap()
        for (side in dcEyes()) {
            val ix = if (side < 0f) 0 else 1
            val x = e.x + side * g
            fill(p, col("white")); c.drawCircle(x, e.y, s, p)
            stroke(p, DC_BLACK, s * 0.08f); c.drawCircle(x, e.y, s, p)
            val an = PIF / 2f + (if (sp == 0) hash(ix, 1) - 0.5f else 1.4f * osc(sp, hash(ix, 2)) * osc(sp * 2 + 1, hash(ix, 3)))
            val r = s * 0.42f; val px = x + cos(an) * r; val py = e.y + sin(an) * r
            fill(p, col("ink")); c.drawCircle(px, py, s * 0.48f * p("pupil"), p)
            fill(p, 0xCCFFFFFF.toInt()); c.drawCircle(px - s * 0.15f, py - s * 0.15f, s * 0.1f, p)
        }
        true
    }
    decal(
        EffectType.STAR_EYES, "Star eyes", "Starstruck: sparkling stars over the eyes, spinning and pulsing.",
        listOf(size("Star size", 0.4f), gapParam(), speed("Spins", 0, 4, 1), n("points", "Points", 3, 10, 5, TrackHint.PLAIN), eyesParam(), lineW(), lineSoft()), "Between the eyes", listOf(col("color", "Stars", 0xFFFFD23F)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val cc = col("color")
        val s = rad * (0.09f + p("size") * 0.22f) * (if (sp == 0) 1f else 0.9f + 0.15f * pulse(sp * 2))
        val path = Path()
        for (side in dcEyes()) {
            val x = e.x + side * g
            star(path, x, e.y, s, i("points"), 0.5f, side * TAU / i("points").toFloat() * sp * t)
            fill(p, cc); c.drawPath(path, p)
            stroke(p, dcInk(cc, 0.4f), s * 0.08f); c.drawPath(path, p)
            fill(p, 0xCCFFFFFF.toInt()); c.drawCircle(x - s * 0.2f, e.y - s * 0.2f, s * 0.12f, p)
        }
        true
    }
    decal(
        EffectType.DOLLAR_EYES, "Dollar eyes", "Cha-ching: dollar signs flipping over the eyes (the text is the sign).",
        listOf(size("Sign size", 0.4f), gapParam(), speed("Flips", 0, 8, 2), eyesParam()), "Between the eyes",
        listOf(col("color", "Signs", 0xFF2ECC71)), text = "$", lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.1f + p("size") * 0.25f); val cc = col("color")
        val sym = m.text.ifEmpty { "$" }
        val sy = if (sp == 0) 1f else max(0.05f, abs(cos(TAU * sp * t)))
        for (side in dcEyes()) {
            val x = e.x + side * g
            dcScaled(c, 1f, sy, x, e.y) { text(c, p, sym, x, e.y, s * 2f, cc, DC_BLACK) }
        }
        true
    }
    decal(
        EffectType.X_EYES, "X eyes", "Knocked out: cartoon X's over the eyes, wobbling.",
        listOf(size("X size", 0.4f), gapParam(), speed("Wobbles", 0, 8, 2), ch("style", "Style", 0, "X X", "> <", "- -", "Spirals"), eyesParam(), lineW(), lineSoft()), "Between the eyes", listOf(col("color", "X", 0xFF1A1A1A)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.06f + p("size") * 0.15f); val cc = col("color")
        val style = i("style"); val path = Path()
        for (side in dcEyes()) {
            val ix = if (side < 0f) 0 else 1
            val x = e.x + side * g
            dcTurned(c, dcWob(12f, sp, ix * 0.5f), x, e.y) {
                for ((col0, wd) in listOf(-1 to 0.55f, cc to 0.32f)) {
                    stroke(p, col0, s * wd)
                    when (style) {
                        1 -> { path.reset(); path.moveTo(x + side * s, e.y - s * 0.8f); path.lineTo(x - side * s * 0.6f, e.y); path.lineTo(x + side * s, e.y + s * 0.8f); c.drawPath(path, p) }
                        2 -> c.drawLine(x - s, e.y, x + s, e.y, p)
                        3 -> { dcSpiral(path, x, e.y, s * 1.2f, 2.5f); c.drawPath(path, p) }
                        else -> { c.drawLine(x - s, e.y - s, x + s, e.y + s, p); c.drawLine(x - s, e.y + s, x + s, e.y - s, p) }
                    }
                }
            }
        }
        true
    }
    decal(
        EffectType.SINGLE_TEAR, "Single tear", "One tear welling up at the eye and rolling down the cheek.",
        listOf(size("Tear size", 0.4f), speed("Tears / loop", 1, 4, 1), ch("eye", "Which eye", 0, "Left", "Right", "Both"), scl("fall", "Fall distance", 2.5f), lineW(), lineSoft()), "Eye", listOf(col("color", "Tear", 0xFF7FD3FF)), lean = 0.5f to 0.42f,
    ) { c, p ->
        val which = i("eye"); val e = anchorAt(if (which == 1) 0.62f else 0.38f, 0.42f); val s = rad * (0.03f + p("size") * 0.08f); val cc = col("color")
        val q = fr(sp * t)
        val grow = cl(q / 0.3f); val fall = cl((q - 0.3f) / 0.7f)
        val y = e.y + s + fall * fall * rad * 0.45f * p("fall")
        val a = 1f - sm(0.85f, 1f, q)
        // the anchor is one eye: the other one is as far to the other side of the middle
        val other = if (which == 2) 2f * bounds.centerX() - e.x else e.x
        for (k in 0..(if (which == 2) 1 else 0)) {
            val ex = if (k == 0) e.x else other
            val x = ex + sin(fall * PIF) * s * 0.6f * (if (k == 0) 1f else -1f)
            if (fall > 0f) { stroke(p, fade(cc, 0.35f * a), s * 0.5f); c.drawLine(ex, e.y + s, x, y, p) }
            val path = Path(); dcDrop(path, x, y, s * (0.4f + 0.6f * grow))
            fill(p, fade(cc, a)); c.drawPath(path, p)
            fill(p, fade(-1, 0.8f * a)); c.drawCircle(x - s * 0.3f, y, s * 0.2f, p)
        }
        true
    }
    decal(
        EffectType.DROOL, "Drool", "A drip of drool stretching from the mouth corner, bobbing.",
        listOf(size("Drip size", 0.4f), speed("Drips", 1, 4, 1), scl("len", "Length", 2.5f), lineW(), lineSoft()), "Mouth corner", listOf(col("color", "Drool", 0xFFB8E8FF)),
    ) { c, p ->
        val m0 = anchorAt(0.62f, 0.72f); val s = rad * (0.03f + p("size") * 0.07f); val cc = col("color")
        val q = fr(sp * t); val sw = sin(PIF * q)
        val len = rad * (0.1f + 0.3f * p("size")) * (0.3f + 0.7f * sw * sw) * p("len")
        val y = m0.y + len; val a = 1f - sm(0.9f, 1f, q)
        stroke(p, fade(cc, 0.85f * a), s * 0.6f); c.drawLine(m0.x, m0.y, m0.x, y - s, p)
        val path = Path(); dcDrop(path, m0.x, y, s)
        fill(p, fade(cc, a)); c.drawPath(path, p)
        stroke(p, fade(dcInk(cc, 0.3f), a * 0.8f), s * 0.15f); c.drawPath(path, p)
        fill(p, fade(-1, a)); c.drawCircle(m0.x - s * 0.35f, y, s * 0.2f, p)
        true
    }
    decal(
        EffectType.SNOT_BUBBLE, "Snot bubble", "The sleepy anime nose bubble: swells and shrinks with each breath, then pops.",
        listOf(size("Bubble size", 0.4f), speed("Breaths", 1, 4, 1), b("pops", "Pops", true), ch("side", "Blows to", 0, "Right", "Left"), lineW(), lineSoft()), "Nose", listOf(col("color", "Bubble", 0xFF9FE2FF)),
    ) { c, p ->
        val n0 = anchorAt(0.55f, 0.52f); val cc = col("color")
        val q = fr(sp * t)
        val br = 0.35f + 0.65f * (q / 0.92f) * (0.75f + 0.25f * sin(TAU * 3f * q))
        val s = rad * (0.05f + p("size") * 0.18f) * br
        val dir = if (i("side") == 1) -1f else 1f
        val x = n0.x + s * 0.8f * dir; val y = n0.y + s * 0.3f
        if (q > 0.92f && i("pops") == 1) {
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
        EffectType.GLOOM_LINES, "Gloom lines", "Anime shock: dark vertical lines hanging over the face.",
        listOf(n("count", "Lines", 3, 12, 7, TrackHint.PLAIN), f("depth", "Down to", 0f, 1f, 0.5f, TrackHint.HEIGHT), speed("Flickers", 0, 8, 2), scl("width", "Width", 1.8f), n("seed", "Seed", 0, 99, 0, TrackHint.PLAIN), lineW()),
        "Head", listOf(col("color", "Gloom", 0xFF4B3A8C)), clip = true,
    ) { c, p ->
        val cc = col("color"); val nl = i("count"); val top = bounds.top; val hd = anchorAt(0.5f, 0.1f)
        val bot = top + bounds.height() * (0.15f + p("depth") * 0.6f)
        val wd = bounds.width() * 0.6f * p("width"); val lw = lineW(u * 0.006f)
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
        EffectType.TONGUE_OUT, "Tongue out", "A cheeky tongue sticking out of the mouth, wagging.",
        listOf(size("Tongue size", 0.4f), speed("Wags", 0, 8, 2), scl("len", "Length", 2f, 0.5f), b("stud", "Piercing", false), lineW(), lineSoft()), "Mouth", listOf(col("color", "Tongue", 0xFFFF6F91)), lean = 0.5f to 0.72f,
    ) { c, p ->
        val m0 = anchorAt(0.5f, 0.72f); val s = rad * (0.08f + p("size") * 0.18f); val cc = col("color")
        dcTurned(c, dcWob(14f), m0.x, m0.y) {
            val len = p("len")
            c.save(); if (len != 1f) c.scale(1f, len, m0.x, m0.y)
            val path = Path()
            path.moveTo(m0.x - s * 0.55f, m0.y); path.lineTo(m0.x - s * 0.55f, m0.y + s * 0.7f)
            path.cubicTo(m0.x - s * 0.55f, m0.y + s * 1.3f, m0.x + s * 0.55f, m0.y + s * 1.3f, m0.x + s * 0.55f, m0.y + s * 0.7f)
            path.lineTo(m0.x + s * 0.55f, m0.y); path.close()
            fill(p, cc); c.drawPath(path, p)
            stroke(p, dcInk(cc, 0.4f), s * 0.08f); c.drawPath(path, p)
            c.drawLine(m0.x, m0.y + s * 0.15f, m0.x, m0.y + s * 0.65f, p)
            fill(p, 0x66FFFFFF); c.drawOval(m0.x - s * 0.4f, m0.y + s * 0.3f, m0.x - s * 0.15f, m0.y + s * 0.6f, p)
            if (i("stud") == 1) dcBall(c, p, m0.x, m0.y + s * 0.78f, s * 0.13f, 0xFFC9CDD6.toInt())
            c.restore()
        }
        true
    }
    decal(
        EffectType.VAMPIRE_FANGS, "Vampire fangs", "Two pointy fangs peeking out of the mouth, with a glint.",
        listOf(size("Fang size", 0.4f), gapParam(0.2f, "Fang distance"), speed("Glints", 0, 4, 1), scl("len", "Length", 2f, 0.5f), b("blood", "Blood drop", false), lineW(), lineSoft()), "Mouth",
        listOf(col("color", "Fangs", 0xFFFFFFFF)), lean = 0.5f to 0.7f,
    ) { c, p ->
        val m0 = anchorAt(0.5f, 0.7f); val s = rad * (0.04f + p("size") * 0.1f); val g = bounds.width() * (0.02f + p("gap") * 0.2f)
        val path = Path(); val st = Path(); val sl = s * p("len")
        for ((ix, side) in DC_SIDES.withIndex()) {
            val x = m0.x + side * g
            path.reset(); path.moveTo(x - s * 0.5f, m0.y); path.quadTo(x - s * 0.3f, m0.y + sl * 0.9f, x, m0.y + sl * 1.5f)
            path.quadTo(x + s * 0.3f, m0.y + sl * 0.9f, x + s * 0.5f, m0.y); path.close()
            fill(p, col("color")); c.drawPath(path, p)
            stroke(p, 0xFF555560.toInt(), s * 0.1f); c.drawPath(path, p)
            val gl = if (sp == 0) 0f else dcBump(fr(sp * t + ix * 0.5f), 0f, 0.2f)
            if (i("blood") == 1 && ix == 1) {
                val q = if (sp == 0) 0.3f else fr(sp * t)
                dcDrop(path, x, m0.y + sl * 1.5f + s * 0.3f + q * s, s * 0.28f)
                fill(p, fade(0xFFD1102A.toInt(), 1f - sm(0.75f, 1f, q))); c.drawPath(path, p)
            }
            if (gl > 0f) { fill(p, fade(0xFFFFF3A0.toInt(), gl)); star(st, x + s * 0.4f, m0.y + s * 0.4f, s * 0.7f * gl, 4, 0.25f); c.drawPath(st, p) }
        }
        true
    }
    decal(
        EffectType.FRECKLES, "Freckles", "A sprinkle of freckles across both cheeks.",
        listOf(n("count", "Freckles", 3, 15, 7, TrackHint.PLAIN), size("Spread", 0.4f), gapParam(0.45f, "Cheek distance"), seed(),
            scl("dot", "Freckle size"), ch("shape", "Shape", 0, "Dots", "Stars", "Hearts")),
        "Between the cheeks", listOf(col("color", "Freckles", 0xFFA0643C)), lean = 0.5f to 0.52f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.52f); val g = dcGap(); val spr = rad * (0.06f + p("size") * 0.12f)
        fill(p, fade(col("color"), 0.8f))
        val shape = i("shape"); val path = Path()
        for ((ix, side) in DC_SIDES.withIndex()) for (k in 0 until i("count")) {
            val x = e.x + side * g + (hash(k, ix, 1) - 0.5f) * spr * 2f
            val y = e.y + (hash(k, ix, 2) - 0.5f) * spr
            val fs = u * (0.004f + 0.004f * hash(k, ix, 3)) * p("dot")
            if (shape == 0) c.drawCircle(x, y, fs, p) else { dcMark(path, shape, x, y, fs * 1.8f); c.drawPath(path, p) }
        }
        true
    }
}

// ---- hats & headwear -----------------------------------------------------------------------------

private fun GenReg.headDecals() {
    decal(
        EffectType.TOP_HAT, "Top hat", "A tall black top hat with a red band, very distinguished.",
        hatParams(tilt = -8f) + scl("height", "Crown height", 2f, 0.4f), "Head top", listOf(col("color", "Hat", 0xFF1E1E24), col("band", "Band", 0xFFC62828)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.03f); val s = rad * (0.22f + p("size") * 0.45f)
        dcTurned(c, p("tilt") + dcWob(5f), hd.x, hd.y) {
            fill(p, col("color"))
            c.drawRoundRect(hd.x - s * 0.78f, hd.y - s * 0.16f, hd.x + s * 0.78f, hd.y + s * 0.04f, s * 0.08f, s * 0.08f, p)
            val top = hd.y - s * (0.1f + 1.05f * p("height"))
            c.drawRect(hd.x - s * 0.46f, if (p("height") == 1f) hd.y - s * 1.15f else top, hd.x + s * 0.46f, hd.y - s * 0.1f, p)
            fill(p, col("band")); c.drawRect(hd.x - s * 0.46f, hd.y - s * 0.4f, hd.x + s * 0.46f, hd.y - s * 0.2f, p)
            val shine = if (p("height") == 1f) hd.y - s * 1.1f else top + s * 0.05f
            if (shine < hd.y - s * 0.44f) { fill(p, 0x30FFFFFF); c.drawRect(hd.x - s * 0.36f, shine, hd.x - s * 0.24f, hd.y - s * 0.44f, p) }
        }
        true
    }
    decal(
        EffectType.COWBOY_HAT, "Cowboy hat", "A wide brown cowboy hat with a curled brim. Yeehaw.",
        hatParams(tilt = 6f) + listOf(scl("brim", "Brim width", 1.6f, 0.6f), lineW(), lineSoft()), "Head top", listOf(col("color", "Hat", 0xFFA0672E), col("band", "Band", 0xFF4A2C12)),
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
            c.save(); if (p("brim") != 1f) c.scale(p("brim"), 1f, hd.x, hd.y)
            fill(p, cc); c.drawPath(brim, p)
            stroke(p, dcInk(cc), s * 0.04f); c.drawPath(brim, p)
            c.restore()
        }
        true
    }
    decal(
        EffectType.WIZARD_HAT, "Wizard hat", "A tall pointy wizard hat with stars, its tip bending.",
        hatParams(tilt = 5f) + listOf(f("bend", "Tip bend", -0.9f, 0.9f, 0.25f, TrackHint.WIDTH), lineW(), lineSoft()), "Head top", listOf(col("color", "Hat", 0xFF3B2A8F), col("stars", "Stars", 0xFFFFD54A)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.04f); val s = rad * (0.25f + p("size") * 0.5f); val cc = col("color")
        val bend = s * (p("bend") + (if (sp == 0) 0f else 0.15f * osc(sp)))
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
        EffectType.SANTA_HAT, "Santa hat", "A red Santa hat with white fur, its pompom swinging.",
        hatParams(tilt = -6f) + listOf(b("flip", "Tip to the left", false), lineW(), lineSoft()), "Head top", listOf(col("color", "Hat", 0xFFD62828), col("fur", "Fur", 0xFFF7F7F7)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.22f + p("size") * 0.45f); val cc = col("color")
        val sw = s * (if (sp == 0) 0f else 0.12f * osc(sp))
        dcTurned(c, p("tilt"), hd.x, hd.y) {
            if (i("flip") == 1) c.scale(-1f, 1f, hd.x, hd.y)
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
        EffectType.BASEBALL_CAP, "Baseball cap", "A sporty cap with its visor to the side (Side: −1 left, 1 right, 0 front).",
        listOf(size("Cap size", 0.4f), f("side", "Visor side", -1f, 1f, 1f, TrackHint.WIDTH), speed("Wobbles", 0, 8, 0), lineW(), lineSoft()),
        "Head top", listOf(col("color", "Cap", 0xFF1F6FEB), col("visor", "Visor", 0xFF0D3B8C)), lean = 0.5f to 0.06f,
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
        EffectType.BEANIE, "Beanie", "A cozy knitted beanie with a bouncing pompom.",
        hatParams() + listOf(scl("pom", "Pompom size", 2f, 0f), lineW(), lineSoft()), "Head top", listOf(col("color", "Beanie", 0xFFE8743B), col("cuff", "Cuff", 0xFFC2551F), col("ball", "Pompom", 0xFFFFFFFF)),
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
            fill(p, col("ball")); c.drawCircle(hd.x, hd.y - s * 0.85f - bob, s * 0.17f * p("pom"), p)
        }
        true
    }
    decal(
        EffectType.CHEF_HAT, "Chef hat", "A puffy white chef's toque.",
        hatParams() + listOf(scl("height", "Puff height", 1.8f, 0.5f), lineW(), lineSoft()), "Head top", listOf(col("color", "Hat", 0xFFFDFDFD)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.22f + p("size") * 0.45f); val cc = col("color")
        val puff = if (sp == 0) 1f else 1f + 0.04f * osc(sp)
        dcTurned(c, p("tilt"), hd.x, hd.y) {
            val edge = dcInk(cc, 0.25f)
            val hk = p("height")
            // the puffs ride on a taller or lower band
            val py = if (hk == 1f) 0f else s * 0.5f * (hk - 1f)
            for (pass in 0..1) {
                if (pass == 0) stroke(p, edge, s * 0.06f) else fill(p, cc)
                c.drawCircle(hd.x - s * 0.32f, hd.y - s * 0.65f - py, s * 0.3f * puff, p)
                c.drawCircle(hd.x + s * 0.32f, hd.y - s * 0.65f - py, s * 0.3f * puff, p)
                c.drawCircle(hd.x, hd.y - s * 0.85f - py, s * 0.36f * puff, p)
                c.drawRect(hd.x - s * 0.4f, hd.y - s * 0.6f - py, hd.x + s * 0.4f, hd.y, p)
            }
            stroke(p, edge, s * 0.025f)
            c.drawLine(hd.x - s * 0.4f, hd.y - s * 0.22f, hd.x + s * 0.4f, hd.y - s * 0.22f, p)
            for (k in -1..1) c.drawLine(hd.x + k * s * 0.18f, hd.y - s * 0.22f, hd.x + k * s * 0.2f, hd.y - s * 0.55f, p)
        }
        true
    }
    decal(
        EffectType.PROPELLER_CAP, "Propeller cap", "A two-tone beanie cap with a spinning propeller.",
        listOf(size("Cap size", 0.4f), ang("tilt", "Tilt", 0f), speed("Spins", 0, 16, 4), b("four", "Four blades", false), lineW(), lineSoft()), "Head top",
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
            if (i("four") == 1) {
                val sy = abs(sin(TAU * sp * t))
                fill(p, col("c")); c.drawOval(hd.x - s * 0.6f * sy, hd.y - s * 0.86f, hd.x + s * 0.6f * sy, hd.y - s * 0.76f, p)
            }
            fill(p, 0xFF333333.toInt()); c.drawCircle(hd.x, hd.y - s * 0.81f, s * 0.05f, p)
        }
        true
    }
    decal(
        EffectType.BUNNY_EARS, "Bunny ears", "Tall bunny ears, one of them flopping.",
        listOf(size("Ear size", 0.4f), gapParam(0.35f, "Ear distance"), speed("Flops", 0, 6, 1), ch("flop", "Floppy ear", 0, "Right", "Left", "Both", "None"), scl("len", "Ear length", 1.6f, 0.5f), lineW(), lineSoft()), "Head top",
        listOf(col("fur", "Fur", 0xFFF5F0F0), col("inner", "Inside", 0xFFFFA8C0)), lean = 0.5f to 0.05f,
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.15f + p("size") * 0.3f); val g = bounds.width() * (0.05f + p("gap") * 0.25f)
        for ((ix, side) in DC_SIDES.withIndex()) {
            val bx = hd.x + side * g
            val which = i("flop"); val len = p("len")
            val flop = if (which == 2 || which == 0 && ix == 1 || which == 1 && ix == 0) 25f + (if (sp == 0) 0f else 20f * (0.5f + 0.5f * osc(sp))) else 0f
            dcTurned(c, side * (8f + flop), bx, hd.y) {
                if (len != 1f) c.scale(1f, len, bx, hd.y)
                fill(p, col("fur")); c.drawOval(bx - s * 0.3f, hd.y - s * 1.9f, bx + s * 0.3f, hd.y + s * 0.1f, p)
                stroke(p, 0x40000000, s * 0.04f); c.drawOval(bx - s * 0.3f, hd.y - s * 1.9f, bx + s * 0.3f, hd.y + s * 0.1f, p)
                fill(p, col("inner")); c.drawOval(bx - s * 0.15f, hd.y - s * 1.65f, bx + s * 0.15f, hd.y - s * 0.15f, p)
            }
        }
        true
    }
    decal(
        EffectType.BEAR_EARS, "Bear ears", "Round teddy bear ears on top of the head, wiggling.",
        listOf(size("Ear size", 0.4f), gapParam(0.5f, "Ear distance"), speed("Wiggles", 0, 6, 1), lineW(), lineSoft()), "Head top",
        listOf(col("fur", "Fur", 0xFF8B5A2B), col("inner", "Inside", 0xFFD9A066)), lean = 0.5f to 0.06f,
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
        EffectType.FLOWER_CROWN, "Flower crown", "A ring of little flowers and leaves across the head.",
        listOf(size("Flower size", 0.4f), n("count", "Flowers", 3, 9, 5, TrackHint.PLAIN), speed("Sways", 0, 4, 1), seed(), scl("width", "Width", 1.6f, 0.5f), scl("rise", "Arch", 2.5f, 0f), lineW(), lineSoft()), "Head top",
        listOf(col("a", "Flowers", 0xFFFF8FB1), col("b", "Flowers 2", 0xFFFFE066), col("leaf", "Leaves", 0xFF5DBB63), col("mid", "Middles", 0xFFFFF6D5)), lean = 0.5f to 0.08f,
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.08f); val nf = i("count"); val s = rad * (0.1f + p("size") * 0.18f)
        val wd = bounds.width() * 0.45f * p("width"); val rise = p("rise")
        dcTurned(c, dcWob(4f), hd.x, hd.y) {
            stroke(p, col("leaf"), s * 0.12f)
            val arc = Path(); arc.moveTo(hd.x - wd, hd.y + s * 0.3f); arc.quadTo(hd.x, if (rise == 1f) hd.y - s * 1.2f else hd.y + s * (0.3f - 1.5f * rise), hd.x + wd, hd.y + s * 0.3f)
            c.drawPath(arc, p)
            for (k in 0 until nf) {
                val q = (k + 0.5f) / nf; val x = hd.x - wd + 2f * wd * q
                val y = hd.y + s * 0.3f - 4f * q * (1f - q) * s * 0.75f * rise
                fill(p, col("leaf")); c.drawOval(x + s * 0.1f, y - s * 0.12f, x + s * 0.6f, y + s * 0.12f, p)
                dcFlower(c, p, x, y, s, if (k % 2 == 0) col("a") else col("b"), col("mid"), hash(k, 1) * TAU)
            }
        }
        true
    }
    decal(
        EffectType.HEADPHONES, "Headphones", "Big headphones over the ears, bumping to the beat.",
        listOf(size("Size", 0.5f), speed("Beats", 0, 16, 4), b("ears", "Cat ears", false), lineW(), lineSoft()), "Head",
        listOf(col("color", "Headphones", 0xFF26262E), col("accent", "Accent", 0xFFFF3D7F)), lean = 0.5f to 0.35f,
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.35f); val wd = bounds.width() * (0.35f + p("size") * 0.2f); val cc = col("color")
        val bump = if (sp == 0) 1f else 1f + 0.08f * (1f - fr(sp * t)).let { it * it }
        val s = wd * 0.35f * bump
        stroke(p, cc, s * 0.22f); p.style = Paint.Style.STROKE
        c.drawArc(RectF(hd.x - wd, hd.y - wd * 1.1f, hd.x + wd, hd.y + wd * 0.9f), 195f, 150f, false, p)
        if (i("ears") == 1) {
            val path = Path()
            for (side in DC_SIDES) {
                val x = hd.x + side * wd * 0.55f; val y = hd.y - wd * 0.93f
                dcPoly(path, x - wd * 0.22f, y + wd * 0.06f * side, x + side * wd * 0.08f, y - wd * 0.42f, x + wd * 0.22f, y - wd * 0.06f * side)
                fill(p, cc); c.drawPath(path, p)
                stroke(p, col("accent"), s * 0.1f); c.drawPath(path, p)
            }
        }
        for (side in DC_SIDES) {
            val x = hd.x + side * wd
            fill(p, cc); c.drawRoundRect(x - s * 0.35f, hd.y - s * 0.6f, x + s * 0.35f, hd.y + s * 0.6f, s * 0.3f, s * 0.3f, p)
            fill(p, col("accent")); c.drawRoundRect(x - s * 0.2f, hd.y - s * 0.4f, x + s * 0.2f, hd.y + s * 0.4f, s * 0.18f, s * 0.18f, p)
        }
        true
    }
    decal(
        EffectType.UNICORN_HORN, "Unicorn horn", "A spiraled rainbow-gold unicorn horn with sparkles.",
        listOf(size("Horn size", 0.4f), ang("tilt", "Tilt", 0f), speed("Sparkles", 0, 6, 2), n("rings", "Spiral lines", 0, 10, 6, TrackHint.PLAIN), lineW(), lineSoft()), "Forehead",
        listOf(col("color", "Horn", 0xFFFFE08A), col("swirl", "Swirl", 0xFFFF9ED8)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.08f); val s = rad * (0.15f + p("size") * 0.35f); val cc = col("color")
        dcTurned(c, p("tilt"), hd.x, hd.y) {
            val cone = Path(); cone.moveTo(hd.x - s * 0.25f, hd.y); cone.lineTo(hd.x, hd.y - s * 1.4f); cone.lineTo(hd.x + s * 0.25f, hd.y); cone.close()
            fill(p, cc); c.drawPath(cone, p)
            c.save(); c.clipPath(cone)
            stroke(p, col("swirl"), s * 0.08f)
            val nr = i("rings")
            for (k in 0 until nr) { val y = hd.y - s * (if (nr == 6) 0.2f else 1.2f / nr) * (k + 0.5f); c.drawLine(hd.x - s * 0.3f, y + s * 0.06f, hd.x + s * 0.3f, y - s * 0.1f, p) }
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
        EffectType.ANTENNAE, "Antennae", "Two springy alien antennae with balls on top, boinging.",
        listOf(size("Length", 0.4f), gapParam(0.3f, "Distance"), speed("Boings", 0, 8, 2), ch("tip", "Tips", 0, "Balls", "Stars", "Hearts", "Diamonds"), scl("ball", "Tip size", 3f, 0.4f), lineW(), lineSoft()), "Head top",
        listOf(col("color", "Stalks", 0xFF2B2B35), col("ball", "Balls", 0xFF7CFC6A)), lean = 0.5f to 0.04f,
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.04f); val s = rad * (0.2f + p("size") * 0.5f); val g = bounds.width() * (0.04f + p("gap") * 0.2f)
        for ((ix, side) in DC_SIDES.withIndex()) {
            val bx = hd.x + side * g
            val sw = side * s * 0.35f + (if (sp == 0) 0f else s * 0.18f * osc(sp, ix * 0.25f))
            val tx = bx + sw; val ty = hd.y - s
            stroke(p, col("color"), s * 0.05f)
            val path = Path(); path.moveTo(bx, hd.y); path.quadTo(bx, hd.y - s * 0.6f, tx, ty); c.drawPath(path, p)
            val br = s * 0.12f * p("ball"); val tip = i("tip")
            fill(p, col("ball"))
            if (tip == 0) c.drawCircle(tx, ty, br, p) else { dcMark(path, if (tip == 3) 4 else tip, tx, ty, br * 1.5f); c.drawPath(path, p) }
            fill(p, 0x99FFFFFF.toInt()); c.drawCircle(tx - br / 3f, ty - br / 3f, br / 3f, p)
        }
        true
    }
    decal(
        EffectType.GRAD_CAP, "Graduation cap", "A mortarboard with a swinging tassel. Congrats!",
        hatParams(tilt = -6f) + listOf(b("flip", "Tassel on the left", false), lineW(), lineSoft()), "Head top", listOf(col("color", "Cap", 0xFF1C1C22), col("tassel", "Tassel", 0xFFFFC21A)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.05f); val s = rad * (0.22f + p("size") * 0.45f); val cc = col("color")
        dcTurned(c, p("tilt"), hd.x, hd.y) {
            if (i("flip") == 1) c.scale(-1f, 1f, hd.x, hd.y)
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
        EffectType.MUSTACHE, "Mustache", "A curly handlebar mustache under the nose, twitching.",
        listOf(size("Mustache size", 0.4f), speed("Twitches", 0, 8, 2), ch("style", "Style", 0, "Handlebar", "Chevron", "Thin"), scl("width", "Width", 1.8f, 0.5f)), "Under the nose", listOf(col("color", "Mustache", 0xFF3B2416)), lean = 0.5f to 0.6f,
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.6f); val s = rad * (0.12f + p("size") * 0.3f)
        val tw = if (sp == 0) 0f else 0.12f * dcBump(fr(sp * t), 0f, 0.2f)
        val path = Path()
        val style = i("style"); val wk = p("width")
        c.save(); if (wk != 1f) c.scale(wk, 1f, n0.x, n0.y)
        for (side in DC_SIDES) {
            val x = n0.x; val y = n0.y
            if (style != 0) {
                val lift = s * tw * 0.6f
                path.reset(); path.moveTo(x, y - s * 0.14f)
                if (style == 1) {
                    path.quadTo(x + side * s * 0.45f, y - s * 0.28f - lift, x + side * s * 0.85f, y + s * 0.18f - lift)
                    path.quadTo(x + side * s * 0.4f, y + s * 0.3f, x, y + s * 0.08f)
                } else {
                    path.quadTo(x + side * s * 0.5f, y - s * 0.2f - lift, x + side * s * 0.95f, y + s * 0.02f - lift)
                    path.quadTo(x + side * s * 0.45f, y - s * 0.02f, x, y)
                }
                path.close(); fill(p, col("color")); c.drawPath(path, p)
                continue
            }
            path.reset(); path.moveTo(x, y - s * 0.12f)
            path.cubicTo(x + side * s * 0.35f, y - s * (0.35f + tw), x + side * s * 0.7f, y - s * 0.1f, x + side * s * 0.85f, y - s * (0.35f + tw))
            path.cubicTo(x + side * s * 1.05f, y - s * 0.5f, x + side * s * 1.1f, y - s * 0.2f, x + side * s * 0.95f, y - s * 0.12f)
            path.cubicTo(x + side * s * 0.75f, y + s * 0.15f, x + side * s * 0.3f, y + s * 0.2f, x, y + s * 0.02f)
            path.close()
            fill(p, col("color")); c.drawPath(path, p)
        }
        c.restore()
        true
    }
    decal(
        EffectType.MONOCLE, "Monocle", "A golden monocle over one eye with a little chain, glinting.",
        listOf(size("Size", 0.4f), speed("Glints", 0, 4, 1), b("left", "Left eye", false), lineW(), lineSoft()), "Eye", listOf(col("color", "Rim", 0xFFD4A22B)),
    ) { c, p ->
        val left = i("left") == 1; val e = anchorAt(if (left) 0.38f else 0.62f, 0.38f); val d = if (left) -1f else 1f; val s = rad * (0.08f + p("size") * 0.18f); val cc = col("color")
        fill(p, 0x33BFE6FF); c.drawCircle(e.x, e.y, s, p)
        stroke(p, cc, s * 0.14f); c.drawCircle(e.x, e.y, s, p)
        stroke(p, cc, s * 0.05f)
        val ch = Path(); ch.moveTo(e.x + d * s * 0.7f, e.y + s * 0.7f); ch.quadTo(e.x + d * s * 1.2f, e.y + s * 2.4f, e.x + d * s * 0.6f, e.y + s * 3.2f); c.drawPath(ch, p)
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
        EffectType.NERD_GLASSES, "Nerd glasses", "Thick black-rimmed glasses, taped in the middle.",
        listOf(size("Lens size", 0.4f), gapParam(), b("tape", "Tape", true), speed("Pushes up", 0, 4, 0), f("round", "Lens rounding", 0f, 0.75f, 0.25f, TrackHint.SOFTNESS), lineW(), lineSoft()), "Between the eyes",
        listOf(col("color", "Frames", 0xFF141414)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val e = anchorAt(0.5f, 0.38f); val g = dcGap(); val s = rad * (0.08f + p("size") * 0.2f); val cc = col("color")
        val dy = if (sp == 0) 0f else -s * 0.15f * dcBump(fr(sp * t), 0f, 0.25f)
        val y = e.y + dy
        for (side in DC_SIDES) {
            val x = e.x + side * g
            fill(p, 0x33D8F0FF); c.drawRoundRect(x - s, y - s * 0.75f, x + s, y + s * 0.75f, s * p("round"), s * p("round"), p)
            stroke(p, cc, s * 0.22f); c.drawRoundRect(x - s, y - s * 0.75f, x + s, y + s * 0.75f, s * p("round"), s * p("round"), p)
            c.drawLine(x + side * s, y - s * 0.3f, x + side * (s * 1.5f), y - s * 0.4f, p)
        }
        stroke(p, cc, s * 0.18f); c.drawLine(e.x - g + s, y - s * 0.2f, e.x + g - s, y - s * 0.2f, p)
        if (i("tape") == 1) { fill(p, 0xFFF4F1E6.toInt()); c.drawRect(e.x - s * 0.2f, y - s * 0.45f, e.x + s * 0.2f, y + s * 0.05f, p) }
        true
    }
    decal(
        EffectType.HEART_GLASSES, "Heart glasses", "Heart-shaped sunglasses, beating with love.",
        listOf(size("Lens size", 0.4f), gapParam(), speed("Beats", 0, 8, 2), lineW(), lineSoft()), "Between the eyes",
        listOf(col("color", "Lenses", 0xFFFF2D6F), col("frame", "Frames", 0xFFFFFFFF)), lean = 0.5f to 0.38f,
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
        EffectType.GLASSES_3D, "3D glasses", "Retro cardboard 3D glasses with a red and a cyan lens.",
        listOf(size("Lens size", 0.4f), gapParam(), speed("Wobbles", 0, 4, 0), lineW(), lineSoft()), "Between the eyes",
        listOf(col("frame", "Frame", 0xFFF5F5F0), col("l", "Left lens", 0xFFFF2B2B), col("r", "Right lens", 0xFF22D3EE)), lean = 0.5f to 0.38f,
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
        EffectType.BOW_TIE, "Bow tie", "A dapper polka-dot bow tie under the chin, wiggling.",
        listOf(size("Tie size", 0.4f), speed("Wiggles", 0, 8, 1), ch("pattern", "Pattern", 0, "Dots", "Stripes", "Plain"), lineW(), lineSoft()), "Neck",
        listOf(col("color", "Tie", 0xFFD7263D), col("dots", "Dots", 0xFFFFFFFF)), lean = 0.5f to 0.92f,
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.92f); val s = rad * (0.1f + p("size") * 0.25f); val cc = col("color")
        dcTurned(c, dcWob(10f), n0.x, n0.y) {
            val path = Path()
            for (side in DC_SIDES) {
                path.reset(); path.moveTo(n0.x, n0.y)
                path.lineTo(n0.x + side * s, n0.y - s * 0.55f); path.quadTo(n0.x + side * s * 1.15f, n0.y, n0.x + side * s, n0.y + s * 0.55f); path.close()
                fill(p, cc); c.drawPath(path, p)
                fill(p, col("dots"))
                when (i("pattern")) {
                    0 -> {
                        c.drawCircle(n0.x + side * s * 0.6f, n0.y - s * 0.15f, s * 0.08f, p); c.drawCircle(n0.x + side * s * 0.75f, n0.y + s * 0.25f, s * 0.08f, p)
                        c.drawCircle(n0.x + side * s * 0.38f, n0.y + s * 0.12f, s * 0.07f, p)
                    }
                    1 -> {
                        c.save(); c.clipPath(path)
                        stroke(p, col("dots"), s * 0.09f)
                        for (k in 1..3) c.drawLine(n0.x + side * s * 0.32f * k - s * 0.2f, n0.y + s * 0.6f, n0.x + side * s * 0.32f * k + s * 0.2f, n0.y - s * 0.6f, p)
                        c.restore()
                    }
                }
                stroke(p, dcInk(cc), s * 0.05f); c.drawPath(path, p)
            }
            fill(p, dcInk(cc, 0.15f)); c.drawRoundRect(n0.x - s * 0.18f, n0.y - s * 0.25f, n0.x + s * 0.18f, n0.y + s * 0.25f, s * 0.08f, s * 0.08f, p)
        }
        true
    }
    decal(
        EffectType.CLOWN_NOSE, "Clown nose", "A shiny red clown nose that squishes like a honk.",
        listOf(size("Nose size", 0.4f), speed("Honks", 0, 8, 2), ch("shape", "Shape", 0, "Round", "Heart", "Star", "Snout"), scl("width", "Width", 2f, 0.4f), f("gloss", "Shine", 0f, 1f, 0.8f, TrackHint.OPACITY)), "Nose", listOf(col("color", "Nose", 0xFFE8202A)),
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.5f); val r = rad * (0.05f + p("size") * 0.12f); val cc = col("color")
        val sq = if (sp == 0) 0f else 0.18f * dcBump(fr(sp * t), 0f, 0.2f); val rx = r * (1f + sq) * p("width"); val ry = r * (1f - sq)
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(n0.x - r * 0.35f, n0.y - r * 0.35f, r * 1.3f, intArrayOf(mix(cc, -1, 0.35f), cc, dcInk(cc, 0.4f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        
        when (i("shape")) {
            0 -> c.drawOval(n0.x - rx, n0.y - ry, n0.x + rx, n0.y + ry, p)
            1, 2 -> { val path = Path(); if (i("shape") == 1) heart(path, n0.x, n0.y, r) else star(path, n0.x, n0.y, r * 1.35f, 5, 0.6f)
                dcScaled(c, rx / r, ry / r, n0.x, n0.y) { c.drawPath(path, p) } }
            else -> {
                c.drawOval(n0.x - rx * 1.3f, n0.y - ry, n0.x + rx * 1.3f, n0.y + ry, p)
                fill(p, dcInk(cc, 0.55f)); for (side in DC_SIDES) c.drawOval(n0.x + side * rx * 0.5f - rx * 0.2f, n0.y - ry * 0.15f, n0.x + side * rx * 0.5f + rx * 0.2f, n0.y + ry * 0.55f, p)
            }
        }
        p.shader = null
        fill(p, withA(-1, ink(p("gloss")))); c.drawOval(n0.x - r * 0.55f, n0.y - r * 0.6f, n0.x - r * 0.15f, n0.y - r * 0.35f, p)
        true
    }
    decal(
        EffectType.BUBBLE_PIPE, "Bubble pipe", "A pipe in the mouth blowing soap bubbles.",
        listOf(size("Pipe size", 0.4f), n("count", "Bubbles", 1, 8, 4, TrackHint.PLAIN), speed("Rises / loop", 1, 4, 1), seed(), scl("bubble", "Bubble size", 3f, 0.4f), scl("rise", "Rise height", 2.5f), lineW(), lineSoft()), "Mouth",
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
            val y = by - s * 0.3f - q * s * 2.5f * p("rise"); val r = s * (0.1f + 0.12f * hash(k, 4)) * dcPop(q, 0.1f) * p("bubble")
            val a = 1f - sm(0.75f, 1f, q)
            stroke(p, fade(fromHsv(fr(q + hash(k, 5)), 0.35f, 1f), 0.9f * a), max(1f, r * 0.12f)); c.drawCircle(x, y, r, p)
            fill(p, fade(-1, 0.8f * a)); c.drawCircle(x - r * 0.4f, y - r * 0.4f, r * 0.15f, p)
        }
        true
    }
    decal(
        EffectType.GOLD_CHAIN, "Gold chain", "A chunky gold chain with a big medallion, swinging and glinting.",
        listOf(size("Chain size", 0.5f), speed("Swings", 0, 4, 1), n("links", "Links", 7, 25, 13, TrackHint.PLAIN), b("medal", "Medallion", true), lineW(), lineSoft()), "Neck", listOf(col("color", "Gold", 0xFFFFC21A)),
        text = "$",
    ) { c, p ->
        val n0 = anchorAt(0.5f, 0.88f); val wd = bounds.width() * (0.18f + p("size") * 0.2f); val cc = col("color")
        val sw = if (sp == 0) 0f else 6f * osc(sp)
        dcTurned(c, sw, n0.x, n0.y - wd * 0.3f) {
            val lr = wd * 0.07f
            val last = i("links") - 1
            for (k in 0..last) {
                val q = k / last.toFloat(); val x = n0.x - wd + 2f * wd * q; val y = n0.y - wd * 0.3f + 4f * q * (1f - q) * wd * 0.4f
                stroke(p, cc, lr * 0.45f); c.drawOval(x - lr, y - lr * 0.7f, x + lr, y + lr * 0.7f, p)
            }
            val my = n0.y + wd * 0.35f; val mr = wd * 0.25f
            if (i("medal") == 1) {
                fill(p, cc); c.drawCircle(n0.x, my, mr, p)
                stroke(p, dcInk(cc, 0.3f), mr * 0.1f); c.drawCircle(n0.x, my, mr * 0.8f, p)
                text(c, p, m.text.ifEmpty { "$" }, n0.x, my, mr * 1.1f, dcInk(cc, 0.35f))
            }
        }
        if (sp != 0) {
            val gl = dcBump(fr(sp * 2 * t), 0f, 0.25f)
            if (gl > 0f) { fill(p, fade(-1, gl)); val st = Path(); star(st, n0.x + wd * 0.18f, n0.y + wd * 0.2f, wd * 0.15f * gl, 4, 0.2f); c.drawPath(st, p) }
        }
        true
    }
    decal(
        EffectType.EYE_PATCH, "Eye patch", "A black pirate eye patch with its strap. Arr!",
        listOf(size("Patch size", 0.4f), b("left", "Left eye", false), b("skull", "Skull", false), lineW(), lineSoft()), "Eye", listOf(col("color", "Patch", 0xFF141414)), lean = 0.5f to 0.38f,
    ) { c, p ->
        val left = i("left") == 1
        val e = anchorAt(if (left) 0.38f else 0.62f, 0.38f); val s = rad * (0.08f + p("size") * 0.18f); val cc = col("color")
        stroke(p, cc, s * 0.12f)
        c.drawLine(bounds.left + bounds.width() * 0.05f, e.y - s * 1.6f, bounds.right - bounds.width() * 0.05f, e.y + s * 0.3f * (if (left) -1f else 1f) - s * 0.6f, p)
        val path = Path(); path.moveTo(e.x - s, e.y - s * 0.5f); path.quadTo(e.x, e.y - s * 0.75f, e.x + s, e.y - s * 0.5f)
        path.quadTo(e.x + s * 0.9f, e.y + s, e.x, e.y + s * 0.95f); path.quadTo(e.x - s * 0.9f, e.y + s, e.x - s, e.y - s * 0.5f); path.close()
        fill(p, cc); c.drawPath(path, p)
        stroke(p, 0x30FFFFFF, s * 0.06f); c.drawPath(path, p)
        if (i("skull") == 1) {
            val y = e.y + s * 0.02f
            stroke(p, -1, s * 0.11f); c.drawLine(e.x - s * 0.45f, y + s * 0.15f, e.x + s * 0.45f, y + s * 0.55f, p); c.drawLine(e.x + s * 0.45f, y + s * 0.15f, e.x - s * 0.45f, y + s * 0.55f, p)
            fill(p, -1); c.drawCircle(e.x, y, s * 0.3f, p); c.drawRect(e.x - s * 0.16f, y + s * 0.18f, e.x + s * 0.16f, y + s * 0.4f, p)
            fill(p, cc); c.drawCircle(e.x - s * 0.11f, y, s * 0.08f, p); c.drawCircle(e.x + s * 0.11f, y, s * 0.08f, p)
        }
        true
    }
    decal(
        EffectType.FACE_MASK, "Face mask", "A pleated face mask over the nose and mouth.",
        listOf(size("Mask size", 0.5f), speed("Breaths", 0, 4, 1), n("pleats", "Pleats", 0, 6, 3, TrackHint.PLAIN), lineW(), lineSoft()), "Mouth", listOf(col("color", "Mask", 0xFFA8D8F0)), lean = 0.5f to 0.65f,
    ) { c, p ->
        val m0 = anchorAt(0.5f, 0.65f); val s = rad * (0.25f + p("size") * 0.4f) * (if (sp == 0) 1f else 1f + 0.03f * osc(sp)); val cc = col("color")
        stroke(p, -1, s * 0.04f)
        c.drawLine(m0.x - s * 0.7f, m0.y - s * 0.2f, m0.x - s * 1.05f, m0.y - s * 0.45f, p); c.drawLine(m0.x + s * 0.7f, m0.y - s * 0.2f, m0.x + s * 1.05f, m0.y - s * 0.45f, p)
        c.drawLine(m0.x - s * 0.7f, m0.y + s * 0.2f, m0.x - s * 1.05f, m0.y - s * 0.3f, p); c.drawLine(m0.x + s * 0.7f, m0.y + s * 0.2f, m0.x + s * 1.05f, m0.y - s * 0.3f, p)
        val path = Path(); path.moveTo(m0.x - s * 0.7f, m0.y - s * 0.3f); path.quadTo(m0.x, m0.y - s * 0.5f, m0.x + s * 0.7f, m0.y - s * 0.3f)
        path.lineTo(m0.x + s * 0.7f, m0.y + s * 0.25f); path.quadTo(m0.x, m0.y + s * 0.6f, m0.x - s * 0.7f, m0.y + s * 0.25f); path.close()
        fill(p, cc); c.drawPath(path, p)
        stroke(p, dcInk(cc, 0.2f), s * 0.025f)
        val np = i("pleats")
        for (j in 0 until np) {
            val y = m0.y + (j - (np - 1) / 2f) * s * (if (np <= 3) 0.15f else 0.45f / np)
            c.drawLine(m0.x - s * 0.65f, y, m0.x + s * 0.65f, y, p)
        }
        c.drawPath(path, p)
        true
    }
    decal(
        EffectType.PACIFIER, "Pacifier", "A baby pacifier in the mouth, bobbing as it's sucked.",
        listOf(size("Size", 0.4f), speed("Sucks", 0, 8, 3), lineW(), lineSoft()), "Mouth",
        listOf(col("color", "Shield", 0xFF7EC8F5), col("ring", "Ring", 0xFFFF9EC7)), lean = 0.5f to 0.72f,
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
        EffectType.ORBIT_PLANETS, "Orbiting planets", "Tiny planets (one with a ring) orbiting around the head.",
        listOf(n("count", "Planets", 1, 6, 3, TrackHint.PLAIN), size("Orbit", 0.5f), speed("Laps", 1, 4, 1), seed(), scl("body", "Planet size")) + orbitParams() +
            listOf(ch("rings", "Rings", 0, "Some", "All", "None"), lineW(), lineSoft()), "Head",
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.2f); val r0 = rad * (0.4f + p("size") * 0.6f); val np = i("count")
        val dir = if (i("rev") == 1) -1 else 1; val flat = p("flat"); val rings = i("rings"); val o = FloatArray(2)
        for (k in 0 until np) {
            val a = TAU * (sp * dir * t + k / np.toFloat())
            dcTilted(o, hd.x, hd.y, cos(a) * r0, sin(a) * r0 * 0.3f * flat)
            val x = o[0]; val y = o[1]
            val pr = u * (0.018f + 0.015f * hash(k, 1)) * (0.8f + 0.2f * sin(a)) * p("body")
            val cc = fromHsv(hash(k, 2), 0.55f, 0.95f)
            if (rings == 1 || rings == 0 && k % 3 == 0) { stroke(p, fade(mix(cc, -1, 0.4f), 0.9f), pr * 0.25f); c.drawOval(x - pr * 1.8f, y - pr * 0.5f, x + pr * 1.8f, y + pr * 0.5f, p) }
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(x - pr * 0.4f, y - pr * 0.4f, pr * 1.5f, intArrayOf(mix(cc, -1, 0.4f), cc, dcInk(cc, 0.5f)), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(x, y, pr, p); p.shader = null
        }
        true
    }
    decal(
        EffectType.FAIRY_DUST, "Fairy dust", "Twinkling magic sparkles drifting down around the element.",
        listOf(n("count", "Sparkles", 4, 30, 14, TrackHint.PLAIN), speed("Falls / loop", 1, 4, 1), seed(), ch("shape", "Shape", 0, "Sparkles", "Stars", "Hearts", "Dots", "Diamonds"),
            scl("mark", "Sparkle size"), scl("spread", "Width"), b("up", "Rises", false)), "Where it falls from",
        listOf(col("color", "Sparkles", 0xFFFFE9A8)),
    ) { c, p ->
        val top = anchorAt(0.5f, 0f); val st = Path(); val cc = col("color")
        for (k in 0 until i("count")) {
            val q = fr(sp * t + hash(k, 1))
            val x = top.x + (hash(k, 2) - 0.5f) * bounds.width() * 1.2f * p("spread") + u * 0.02f * sin(TAU * (2 * q + hash(k, 3)))
            val y = top.y - bounds.height() * 0.1f + (if (i("up") == 1) 1f - q else q) * bounds.height() * 1.1f
            val tw = 0.5f + 0.5f * sin(TAU * (4 * q + hash(k, 4)))
            val r = u * (0.008f + 0.012f * hash(k, 5)) * tw * p("mark")
            fill(p, fade(mix(cc, fromHsv(hash(k, 6), 0.5f, 1f), 0.4f), dcLife(q, 0.1f, 0.3f)))
            if (i("shape") == 0) star(st, x, y, r, 4, 0.3f) else dcMark(st, i("shape"), x, y, r)
            c.drawPath(st, p)
        }
        true
    }
    decal(
        EffectType.FLOWER_POPS, "Flower pops", "Little flowers popping up around the element and fading.",
        listOf(n("count", "Flowers", 2, 12, 6, TrackHint.PLAIN), size("Size", 0.4f), speed("Pops / loop", 1, 4, 1), seed(), scl("dist", "Distance", 1.8f, 0.3f), ch("mode", "Colors", 0, "Mixed", "One color")), null,
        listOf(col("color", "Petals", 0xFFFF8FB1), col("mid", "Middles", 0xFFFFD23F)),
    ) { c, p ->
        val s0 = u * (0.03f + p("size") * 0.06f)
        for (k in 0 until i("count")) {
            val q = fr(sp * t + hash(k, 1)); val sc = dcPop(q, 0.2f) * (1f - sm(0.7f, 1f, q))
            if (sc <= 0.01f) continue
            val a = TAU * hash(k, 2); val rr = (0.55f + 0.15f * hash(k, 3)) * p("dist")
            val x = bounds.centerX() + cos(a) * bounds.width() * rr; val y = bounds.centerY() + sin(a) * bounds.height() * rr
            dcFlower(c, p, x, y, s0 * sc, if (i("mode") == 1) col("color") else fromHsv(hash(k, 4), 0.45f, 1f), col("mid"), q * PIF)
        }
        true
    }
    decal(
        EffectType.MOTION_LINES, "Motion lines", "Cartoon whoosh lines trailing behind the element.",
        listOf(ang("angle", "Direction", 180f), n("count", "Lines", 2, 8, 4, TrackHint.PLAIN), speed("Flickers", 0, 12, 4), seed(), scl("dist", "Distance", 2f, 0.3f), scl("len", "Length"), scl("spread", "Spread"), lineW(), lineSoft()), null,
        listOf(col("color", "Lines", 0xFF2A2A2A)),
    ) { c, p ->
        val an = Math.toRadians(p("angle").toDouble()).toFloat(); val dx = cos(an); val dy = sin(an)
        val nl = i("count"); val r0 = rad * 0.9f * p("dist")
        for (k in 0 until nl) {
            val off = (k - (nl - 1) / 2f) / max(1f, (nl - 1) / 2f) * rad * 0.6f * p("spread")
            val jit = if (sp == 0) 0f else hash(k, step(sp * 2) + 1)
            val st = r0 + rad * 0.1f * jit; val len = rad * (0.35f + 0.35f * hash(k, 3)) * (if (sp == 0) 1f else 0.7f + 0.3f * jit) * p("len")
            val bx = bounds.centerX() + dx * st - dy * off; val by = bounds.centerY() + dy * st + dx * off
            stroke(p, fade(col("color"), 0.85f), u * 0.007f); c.drawLine(bx, by, bx + dx * len, by + dy * len, p)
        }
        true
    }
    decal(
        EffectType.IMPACT_STARS, "Impact stars", "A comic hit: little stars and lines bursting from a spot.",
        listOf(size("Burst size", 0.4f), speed("Hits / loop", 1, 6, 2), n("rays", "Lines", 0, 16, 8, TrackHint.PLAIN), n("stars", "Stars", 0, 10, 4, TrackHint.PLAIN), lineW(), lineSoft()), "Hit spot",
        listOf(col("color", "Stars", 0xFFFFD23F), col("ink", "Outline", 0xFF000000)),
    ) { c, p ->
        val hp = anchorAt(0.8f, 0.2f); val s = rad * (0.15f + p("size") * 0.35f); val q = fr(sp * t)
        val k0 = easeOutBack(cl(q / 0.3f)); val a = 1f - sm(0.6f, 1f, q)
        val st = Path()
        stroke(p, fade(col("ink"), a), s * 0.04f)
        val nr = i("rays"); val ns = i("stars")
        for (j in 0 until nr) { val an = TAU * j / nr.toFloat(); c.drawLine(hp.x + cos(an) * s * 0.3f * k0, hp.y + sin(an) * s * 0.3f * k0, hp.x + cos(an) * s * 0.65f * k0, hp.y + sin(an) * s * 0.65f * k0, p) }
        for (j in 0 until ns) {
            val an = TAU * (j / ns.toFloat() + 0.125f); val x = hp.x + cos(an) * s * 0.8f * k0; val y = hp.y + sin(an) * s * 0.8f * k0
            star(st, x, y, s * 0.18f * k0, 5, 0.45f, q * TAU / 5f * 2f)
            fill(p, fade(col("color"), a)); c.drawPath(st, p)
            stroke(p, fade(col("ink"), a), s * 0.025f); c.drawPath(st, p)
        }
        true
    }
    decal(
        EffectType.SWEAT_SPLASH, "Nervous sweat", "Sweat droplets flying off the head on both sides.",
        listOf(n("count", "Drops", 2, 10, 4, TrackHint.PLAIN), speed("Splashes", 1, 6, 2), seed(), scl("drop", "Drop size"), scl("dist", "Distance", 2f, 0.4f)), "Head",
        listOf(col("color", "Drops", 0xFF8FD8FF)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.15f); val path = Path(); val cc = col("color"); val nd = i("count")
        for (k in 0 until nd) {
            val side = if (k % 2 == 0) -1f else 1f
            val q = fr(sp * t + hash(k, 1) * 0.3f)
            val an = -PIF / 2f + side * (0.5f + 0.6f * hash(k, 2))
            val d = rad * (0.4f + 0.6f * q) * p("dist")
            val x = hd.x + cos(an) * d; val y = hd.y + sin(an) * d + q * q * rad * 0.3f
            val s = u * 0.014f * (1f - 0.4f * q) * p("drop")
            dcTurned(c, Math.toDegrees((an + PIF / 2f).toDouble()).toFloat(), x, y) {
                dcDrop(path, x, y, s); fill(p, fade(cc, 1f - sm(0.6f, 1f, q))); c.drawPath(path, p)
            }
        }
        true
    }
    decal(
        EffectType.QUESTION_MARKS, "Question marks", "Confused? Question marks popping up above the head.",
        listOf(n("count", "Marks", 1, 5, 3, TrackHint.PLAIN), size("Size", 0.4f), speed("Pops / loop", 1, 4, 1), seed(), scl("gap", "Spacing"), f("fan", "Fan", -45f, 45f, 15f, TrackHint.ANGLE, "%.0f°")), "Head top",
        listOf(col("color", "Marks", 0xFF3D7BFF)), text = "?",
    ) { c, p ->
        val hd = anchorAt(0.5f, 0f); val s = rad * (0.15f + p("size") * 0.3f); val nq = i("count"); val sym = m.text.ifEmpty { "?" }
        for (k in 0 until nq) {
            val q = fr(sp * t + k / nq.toFloat())
            val sc = dcPop(q, 0.15f); val a = 1f - sm(0.7f, 1f, q)
            val x = hd.x + (k - (nq - 1) / 2f) * s * 0.9f * p("gap"); val y = hd.y - s * 0.6f - q * s * 0.5f
            dcTurned(c, (k - (nq - 1) / 2f) * p("fan") + dcWob(8f, sp, k * 0.3f), x, y) {
                text(c, p, sym, x, y, s * (0.8f + 0.3f * hash(k, 1)) * sc, fade(col("color"), a), fade(-1, a))
            }
        }
        true
    }
    decal(
        EffectType.LOVE_LETTERS, "Love letters", "Envelopes sealed with a heart floating up and swaying.",
        listOf(n("count", "Letters", 1, 6, 3, TrackHint.PLAIN), size("Size", 0.4f), speed("Rises / loop", 1, 4, 1), seed(), scl("rise", "Rise height"), scl("spread", "Width"), lineW(), lineSoft()), "Where they start",
        listOf(col("color", "Envelope", 0xFFFFF4F7), col("heart", "Heart", 0xFFFF2D55)),
    ) { c, p ->
        val src = anchorAt(0.5f, 0.3f); val s = rad * (0.08f + p("size") * 0.15f); val path = Path()
        for (k in 0 until i("count")) {
            val q = fr(sp * t + hash(k, 1))
            val x = src.x + (hash(k, 2) - 0.5f) * rad * 1.4f * p("spread") + s * 0.8f * sin(TAU * (q + hash(k, 3)))
            val y = src.y - q * rad * 1.1f * p("rise"); val a = dcLife(q, 0.1f, 0.3f)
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
        EffectType.LEAF_SWIRL, "Leaf swirl", "Leaves swirling around the element in the wind.",
        listOf(n("count", "Leaves", 3, 16, 8, TrackHint.PLAIN), size("Swirl size", 0.5f), speed("Laps", 1, 4, 1), seed(), scl("leaf", "Leaf size")) + orbitParams() + listOf(lineW(), lineSoft()), "Center",
        listOf(col("a", "Leaves", 0xFF6CC04A), col("b", "Leaves 2", 0xFFF2A33A)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val r0 = rad * (0.7f + p("size") * 0.6f); val nl = i("count")
        val dir = if (i("rev") == 1) -1 else 1; val flat = p("flat"); val o = FloatArray(2)
        for (k in 0 until nl) {
            val a = TAU * (sp * dir * t + k / nl.toFloat()); val rr = r0 * (0.85f + 0.3f * hash(k, 1))
            dcTilted(o, ce.x, ce.y, cos(a) * rr, sin(a) * rr * 0.45f * flat + rad * 0.15f * sin(2f * a + k))
            val x = o[0]; val y = o[1]
            val ls = u * (0.015f + 0.01f * hash(k, 2)) * p("leaf")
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
        EffectType.SNOWFLAKE_RING, "Snowflake ring", "A ring of snowflakes circling the element, slowly turning.",
        listOf(n("count", "Flakes", 3, 14, 7, TrackHint.PLAIN), size("Ring size", 0.5f), speed("Laps", 1, 4, 1), scl("flake", "Flake size"), n("arms", "Arms", 3, 10, 6, TrackHint.PLAIN)) + orbitParams() + listOf(lineW(), lineSoft()), "Center",
        listOf(col("color", "Flakes", 0xFFDDF3FF)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val r0 = rad * (0.7f + p("size") * 0.6f); val nf = i("count"); val cc = col("color")
        val dir = if (i("rev") == 1) -1 else 1; val flat = p("flat"); val arms = i("arms"); val o = FloatArray(2)
        for (k in 0 until nf) {
            val a = TAU * (sp * dir * t + k / nf.toFloat())
            dcTilted(o, ce.x, ce.y, cos(a) * r0, sin(a) * r0 * 0.4f * flat)
            val x = o[0]; val y = o[1]
            val fs = u * (0.018f + 0.006f * (1f + sin(a))) * p("flake")
            stroke(p, fade(0xFF5A8FB8.toInt(), 0.5f), fs * 0.3f)
            for (pass in 0..1) {
                if (pass == 1) stroke(p, cc, fs * 0.14f)
                for (j in 0 until arms) {
                    val b = TAU * j / arms.toFloat() + a; val ex = x + cos(b) * fs; val ey = y + sin(b) * fs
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
        EffectType.LIGHT_ORBS, "Light orbs", "Soft glowing orbs circling the element.",
        listOf(n("count", "Orbs", 1, 10, 4, TrackHint.PLAIN), size("Orbit", 0.5f), speed("Laps", 1, 4, 1), seed(), scl("orb", "Orb size")) + orbitParams() + b("both", "Both ways", true), "Center",
        listOf(col("color", "Light", 0xFF9FE8FF)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.5f); val r0 = rad * (0.6f + p("size") * 0.7f); val no = i("count")
        val dir = if (i("rev") == 1) -1 else 1; val flat = p("flat"); val both = i("both") == 1; val o = FloatArray(2)
        for (k in 0 until no) {
            val a = TAU * (sp * t * (if (!both || k % 2 == 0) dir else -dir) + k / no.toFloat())
            dcTilted(o, ce.x, ce.y, cos(a) * r0 * (0.9f + 0.2f * hash(k, 1)), sin(a) * r0 * 0.5f * flat + rad * 0.2f * sin(TAU * (sp * t + hash(k, 2))))
            val x = o[0]; val y = o[1]
            val r = u * (0.03f + 0.02f * hash(k, 3)) * p("orb"); val cc = mix(col("color"), fromHsv(hash(k, 4), 0.5f, 1f), 0.3f)
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(x, y, r, intArrayOf(fade(-1, 0.95f), fade(cc, 0.6f), fade(cc, 0f)), floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, p); p.shader = null
        }
        true
    }
    decal(
        EffectType.LUCKY_CLOVERS, "Lucky clovers", "Four-leaf clovers floating up and spinning. Good luck!",
        listOf(n("count", "Clovers", 1, 10, 4, TrackHint.PLAIN), size("Size", 0.4f), speed("Rises / loop", 1, 4, 1), seed(), n("leaves", "Leaves", 3, 6, 4, TrackHint.PLAIN), scl("rise", "Rise height"), lineW(), lineSoft()), "Where they start",
        listOf(col("color", "Clovers", 0xFF2FB34A)),
    ) { c, p ->
        val src = anchorAt(0.5f, 0.7f); val s0 = u * (0.02f + p("size") * 0.04f); val path = Path(); val cc = col("color")
        for (k in 0 until i("count")) {
            val q = fr(sp * t + hash(k, 1)); val a = dcLife(q, 0.15f, 0.3f)
            val x = src.x + (hash(k, 2) - 0.5f) * rad * 1.8f + s0 * sin(TAU * (q + hash(k, 3)))
            val y = src.y - q * rad * 1.3f * p("rise")
            dcTurned(c, 360f * q * (if (k % 2 == 0) 1f else -1f), x, y) {
                val leaves = i("leaves")
                for (j in 0 until leaves) {
                    dcTurned(c, 360f / leaves * j, x, y) { heart(path, x, y - s0 * 0.55f, s0 * 0.5f); fill(p, fade(cc, a)); c.drawPath(path, p) }
                }
                stroke(p, fade(dcInk(cc, 0.3f), a), s0 * 0.15f); c.drawLine(x, y, x + s0 * 0.4f, y + s0 * 0.9f, p)
            }
        }
        true
    }
    decal(
        EffectType.SPOOKY_BATS, "Spooky bats", "Little bats flapping in loops around the head.",
        listOf(n("count", "Bats", 1, 8, 3, TrackHint.PLAIN), size("Size", 0.4f), speed("Laps", 1, 4, 1), seed(), n("flap", "Flaps per lap", 0, 16, 8), scl("flat", "Flight height", 3f, 0f)), "Head",
        listOf(col("color", "Bats", 0xFF221A2E), col("eyes", "Eyes", 0xFFFF4D4D)),
    ) { c, p ->
        val hd = anchorAt(0.5f, 0.15f); val r0 = rad * 0.7f; val s = u * (0.02f + p("size") * 0.035f); val cc = col("color")
        for (k in 0 until i("count")) {
            val a = TAU * (sp * t + hash(k, 1))
            val x = hd.x + cos(a) * r0 * (1f + 0.2f * sin(2f * a)); val y = hd.y - r0 * 0.3f + sin(2f * a) * r0 * 0.3f * p("flat")
            val flap = sin(TAU * (i("flap") * sp * t + hash(k, 2)))
            val path = Path()
            for (side in DC_SIDES) {
                path.reset(); path.moveTo(x, y)
                path.quadTo(x + side * s, y - s * (0.6f + 0.6f * flap), x + side * s * 2f, y - s * 0.3f * flap)
                path.quadTo(x + side * s * 1.4f, y + s * 0.1f, x + side * s * 1.2f, y + s * 0.4f)
                path.quadTo(x + side * s * 0.8f, y + s * 0.1f, x, y + s * 0.3f); path.close()
                fill(p, cc); c.drawPath(path, p)
            }
            fill(p, cc); c.drawOval(x - s * 0.35f, y - s * 0.3f, x + s * 0.35f, y + s * 0.45f, p)
            fill(p, col("eyes")); c.drawCircle(x - s * 0.12f, y, s * 0.06f, p); c.drawCircle(x + s * 0.12f, y, s * 0.06f, p)
        }
        true
    }
    decal(
        EffectType.MINI_GHOSTS, "Mini ghosts", "Small friendly ghosts floating around, bobbing and fading.",
        listOf(n("count", "Ghosts", 1, 6, 3, TrackHint.PLAIN), size("Size", 0.4f), speed("Laps", 1, 4, 1), seed(), n("bobs", "Bobs per lap", 0, 8, 3)) + orbitParams() + listOf(lineW(), lineSoft()), "Center",
        listOf(col("color", "Ghosts", 0xFFF4F7FF)),
    ) { c, p ->
        val ce = anchorAt(0.5f, 0.4f); val r0 = rad * 0.85f; val s = u * (0.025f + p("size") * 0.04f); val cc = col("color"); val ng = i("count")
        val dir = if (i("rev") == 1) -1 else 1; val flat = p("flat"); val o = FloatArray(2)
        for (k in 0 until ng) {
            val a = TAU * (sp * dir * t + k / ng.toFloat())
            dcTilted(o, ce.x, ce.y, cos(a) * r0, sin(a) * r0 * 0.35f * flat)
            val x = o[0]; val y = o[1] + s * 0.4f * sin(TAU * (i("bobs") * sp * t + hash(k, 1)))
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
