package com.subspace.stickerlab.ui.common

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/** What the picture in a [BubbleSlider]'s box shows: what the value does to a small element. */
enum class BubblePic { PLAIN, BLUR, OPACITY, SIZE, COPIES, SOFTER, SHRINKS, DISTANCE, ANGLE, TURNS, HUE, MOVE_X, MOVE_Y, SQUISH, GLOW, OUTLINE, POINTS, DEPTH, SHADOW, VIVID, WAVE, SHAKE, SPEED,
    HEIGHT, WIDTH, TILT, TWIST, CONTRAST, DENSITY, GRAIN, VIGNETTE, CORNERS, TRAIL, DASHES, TIME, BOUNCE, SPACING, FADE, COLORS, SPARKLE, LEVEL, FALL, SEED, CYCLES, STEPS, CELLS, LAYERS, SPREAD, SHADE, BEND, RUNOUT, HALO, LINE, LINE_LONG, SPAN, REST,
    // what changes from one copy (ghost, row) to the next: [series]
    PER_SIZE, PER_SMALLER, PER_BLUR, PER_FADE, PER_TURN, PER_STEP, PER_DEPTH }

private val TILTED = Regex("tilt|slant|^lean$|^rocking$|^fan$")

// (the first that fits is taken)
private val PIC_WORDS = listOf(
    BubblePic.SHRINKS to Regex("shrinks while"),
    BubblePic.SOFTER to Regex("softer further"),
    BubblePic.TURNS to Regex("(turn|spin|rotat|orbit|circle).*/ loop|^spin$|^tumble$"),
    BubblePic.SPEED to Regex("^speed$|gradient flow|^wind$|^travel$|^drift$|stronger when faster|(speed|moves|scroll|flow|travel|drift).*/ loop"),
    BubblePic.SPREAD to Regex("^(?!hue|angle|time|direction).*spread|scatter|dispers|drifts? apart|^(smoke|clouds?|puffs?|wisps|fog|steam)$"),
    BubblePic.SEED to Regex("\\bseed\\b|random|shuffle|big and small|other pattern"),
    BubblePic.STEPS to Regex("\\bsteps\\b|posteri|stop-motion"),
    // (parts of the time)
    BubblePic.SPAN to Regex("(flash|blink|burst|sweep|pulse) length|^on for$|\\(of the loop\\)"),
    BubblePic.REST to Regex("^rests|^hold( |$)|^pause$|^stays (for|there|open|folded|down|finished)|^(still|static) time$"),
    BubblePic.TIME to Regex("^time |delay|starts at|ends at|one after another|^start frame$|time$|^duration$"),
    BubblePic.HALO to Regex("^(?!.*(loop|blink|flicker|pulse|glowing edge)).*(\\bhalo|glow|\\baura\\b|^bloom$|\\(bloom\\))"),
    BubblePic.VIGNETTE to Regex("dark (corners|edges|rims?)|vignette|darken the"),
    BubblePic.CORNERS to Regex("round(ed|ness)|^corners$|^bevel$"),
    BubblePic.GRAIN to Regex("grain|dust|noise|dither|flecks|fibers|scratches|speck"),
    BubblePic.DASHES to Regex("dash|stitch|scanlines|streaks$|^bands$|banding"),
    BubblePic.RUNOUT to Regex("(fade|shade|shadow|reflection|beam|ray|smear|streak|stream) length|shade reaches|shadow reach"),
    BubblePic.TRAIL to Regex("(trail|tail|drip|stroke|run) length|^trails?$|afterimage|^smear$"),
    BubblePic.SPARKLE to Regex("^stars$|sparkl|twinkl|glitter"),
    BubblePic.CONTRAST to Regex("contrast|lifted blacks|^relief$"),
    BubblePic.COLORS to Regex("hue (range|drift|spread)|color (variety|range|bands|noise|left)|first hue|cooler|rainbow|second color"),
    BubblePic.FADE to Regex("^fades?( |$)|fade out"),
    BubblePic.SPACING to Regex("spacing|\\bgaps?\\b|space between|distance apart"),
    BubblePic.DENSITY to Regex("density|coverage|^amount$|^detail$|variety"),
    BubblePic.BOUNCE to Regex("bounc|bob height|^hop"),
    BubblePic.FALL to Regex("gravity|^falls$|^sag$|^drips$|^rain$"),
    BubblePic.TWIST to Regex("twist|swirl|^curl$|^coils$|^winding$"),
    BubblePic.LEVEL to Regex("threshold|tolerance|^level$|horizon|cut at|street level|^balance$"),
    BubblePic.BLUR to Regex("blur|soft|feather|falloff|out of focus|^haze$|^mist$|^fuzz$"),
    BubblePic.VIVID to Regex("saturation|vivid|color (strength|boost)|picture colou?rs?|^tint$|^warmth$"),
    BubblePic.BEND to Regex("^bends?( |$)|^bulge|^barrel|^curved?$"),
    BubblePic.SHADE to Regex("light and shad|^shad(e|ing)$|(fold|facet|edge|side) shading"),
    BubblePic.SHADOW to Regex("^shadow$|shadow strength"),
    BubblePic.GLOW to Regex("^(shine|gloss|highlight|light|flash|brightness|exposure|shimmer|glowing edge)$"),
    BubblePic.OUTLINE to Regex("^outline$|(outline|border|edge|rim|brim|bezel) (width|thickness)"),
    // (how thick and how long something thin is: other pictures than for the size of a thing)
    BubblePic.LINE to Regex("line (width|thickness|weight)|(stroke|wire|band|beam|thread|crack|streak|drip|stripe|ray|vein|seam|crease|groove|rope|cord|string|hair|tube|pipe|pen|brush|ribbon|strip|arc|grout|grid|yarn|tendril|bolt|branch|scratch) (width|thickness)|^thickness$"),
    BubblePic.LINE_LONG to Regex("^length$|(line|cord|rope|string|hair|arm|arc|thread|yarn|spike|needle|tentacle|tongue|wire|tassel|ribbon|stripe|tube|wick|whisker|antenna|leg) length"),
    BubblePic.DEPTH to Regex("(point|ridge|spike|notch) depth"),
    BubblePic.POINTS to Regex("^(points|sides|petals|spikes|rays|star points|corners count)$"),
    BubblePic.WAVE to Regex("\\bwav|wobbl|^sway|^swing$|ripple|^bobbing$|^breathing$"),
    BubblePic.SHAKE to Regex("shake|jitter|jagged|rough|crooked|ragged|uneven|^messy$|^crunch$|^flicker$"),
    BubblePic.TILT to TILTED,
    BubblePic.SQUISH to Regex("squash|squish|^stretch$"),
    BubblePic.OPACITY to Regex("dark|strongly|^ink$|opacity|strength|see-through|transparen|intensity"),
    BubblePic.COPIES to Regex("^(shadows|copies|lines|layers|echoes|number|rings|ghosts)$|\\bcount\\b|how many|number of|copies"),
    BubblePic.HEIGHT to Regex("height"),
    BubblePic.WIDTH to Regex("width$|window length|^reach$|^how far$"),
    BubblePic.SIZE to Regex("size|scale|zoom|radius|width|thick"),
    BubblePic.MOVE_X to Regex("^x$|^across$|left / right|(position|offset|anchor|panning|shift|frame|center|scale) x$|sideways"),
    BubblePic.MOVE_Y to Regex("^y$|^lift$|up / down|(position|offset|anchor|panning|shift|frame|center|scale) y$"),
    BubblePic.DISTANCE to Regex("distance|how far|lag apart|aberration|offset|shift"),
    BubblePic.LAYERS to Regex("depth"),
    BubblePic.CELLS to Regex("\\bcells?\\b|\\bgrid\\b|mosaic"),
    // (what counts something in the loop, then what counts things)
    BubblePic.CYCLES to Regex("loop$|per loop|^times|^(pulses|breaths|breathes|beats|flickers|flashes|blinks|flips|sweeps|swings|rounds|laps|turns|spins|slides|jumps|shimmers|glints|wiggles|bobs|drifts|passes|rises|flutters|runs round|orbit)$"),
    BubblePic.COPIES to Regex("repeats|^(stripes|rows|beams|drops|dots|pieces|sparks|lights|arms|bubbles|flowers|hearts|puffs|folds|edge lines|columns|cracks|flowers|balls|leaves)$"),
)

private val PER = Regex("per (copy|ghost|step|row|layer)|each copy|smaller on the way|(depth|blur) of the copies")

/** The picture of a value that adds up from copy to copy. */
private fun perPic(l: String): BubblePic? = when {
    !PER.containsMatchIn(l) -> null
    l.startsWith("smaller") || l.startsWith("shrink") -> BubblePic.PER_SMALLER
    Regex("^(size|grow|scale)").containsMatchIn(l) -> BubblePic.PER_SIZE
    Regex("blur|soft").containsMatchIn(l) -> BubblePic.PER_BLUR
    Regex("fade|opacity|strength").containsMatchIn(l) -> BubblePic.PER_FADE
    Regex("turn|tilt|rotat|angle").containsMatchIn(l) -> BubblePic.PER_TURN
    Regex("^(offset|step|shift|distance|spacing)").containsMatchIn(l) -> BubblePic.PER_STEP
    l.startsWith("depth") -> BubblePic.PER_DEPTH
    else -> null
}

/** The picture for a value, by its name and how its number is written; [whole] numbers without one of their own count something. */
fun bubblePicOf(label: String, format: String = "", whole: Boolean = false): BubblePic {
    val l = label.trim().lowercase()
    perPic(l)?.let { return it }
    if (format.contains("°")) return if (Regex("\\bhue\\b").containsMatchIn(l)) BubblePic.HUE else if (TILTED.containsMatchIn(l)) BubblePic.TILT else BubblePic.ANGLE
    if (l.startsWith("time ")) return BubblePic.PLAIN
    return PIC_WORDS.firstOrNull { it.second.containsMatchIn(l) }?.first ?: if (whole) BubblePic.COPIES else BubblePic.PLAIN
}

private val SHORT = mapOf(
    "Stop-motion poses / loop (0 = smooth)" to "Stop-motion", "Fade in and out over the loop" to "Fade", "Fades in and out" to "Fade",
    "Shadow size" to "Size", "Softer further away" to "Softer", "Shrinks while the element is up" to "Shrinks", "Light turns / loop" to "Turns",
    "Bends up a wall" to "Up a wall", "Pattern size" to "Pattern", "Shadow color" to "Shadow", "Last shadow's color (see-through = same)" to "Last one",
    "Gradient from" to "From", "Gradient middle (see-through = none)" to "Middle", "Gradient to" to "To", "Gradient angle" to "Angle", "Gradient repeats" to "Repeats",
    "Gradient moves / loop" to "Moves", "Gradient strength" to "Strength",
)

/** A name short enough for under a bubble: without what stands in brackets behind it. */
internal fun bubbleName(label: String): String = SHORT[label] ?: label.substringBefore(" (").substringBefore(" / loop").removeSuffix(" color").ifBlank { label }

/** [t]: the value 0..1 of its range (it may swing over a little), [v] itself, [zero]: where 0 is, [angle] (degrees) of the same effect when it has one, [time] in seconds, [lift] 0..1, [sun]: an angle is where light comes from, else simply a direction. */
internal class BubbleLook(val t: Float, val v: Float, val zero: Float, val whole: Boolean, val angle: Float, val time: Float, val lift: Float, val sun: Boolean = false)

private const val RAD = (PI / 180).toFloat()
private val SUN = Color(0xFFFFD35C)
private val HALO_IN = Color(0xFFFFE066)
private val HALO_OUT = Color(0xFFA64DFF)

private fun up(k: BubbleLook) = if (k.t > 0f) k.lift else 0.5f
/** So many planes stand for a count: itself up to 8, beyond that slowly more. */
private fun copies(k: BubbleLook): Float = if (k.whole) abs(k.v).let { if (it <= 8f) it else 8f + 6f * k.t.coerceIn(0f, 1f) } else 1f + 7f * k.t.coerceIn(0f, 1f)

/** A disc whose edge is soft by [b] (0..1). */
private fun DrawScope.soft(x: Float, y: Float, r: Float, b: Float, a: Float, c: Color) {
    val big = r * (1f + 0.55f * b)
    if (big <= 0f || a <= 0f) return
    val core = ((1f - b).coerceAtLeast(0f) * r / big).coerceIn(0f, 0.99f)
    drawCircle(Brush.radialGradient(0f to c, core to c, 1f to c.copy(alpha = if (b < 0.02f) c.alpha else 0f), center = Offset(x, y), radius = big), big, Offset(x, y), alpha = a.coerceIn(0f, 1f))
}

private fun DrawScope.sun(x: Float, y: Float) {
    drawCircle(SUN, 7f, Offset(x, y))
    for (i in 0 until 8) { val a = i * 45 * RAD; drawLine(SUN, Offset(x + 10f * cos(a), y + 10f * sin(a)), Offset(x + 14f * cos(a), y + 14f * sin(a)), 3f, StrokeCap.Round) }
}

/** The small element itself: a square with round corners, [r] half its width. */
private fun DrawScope.piece(x: Float, y: Float, r: Float, c: Color, line: Color, a: Float = 1f) {
    val at = Offset(x - r, y - r); val size = Size(2 * r, 2 * r); val round = CornerRadius(r * 0.4f)
    drawRoundRect(c, at, size, round, alpha = a)
    drawRoundRect(line, at, size, round, style = Stroke(3f), alpha = a)
}

/** A closed shape of [n] points around the middle, each as far out as [r] says for its number. */
private fun round(n: Int, r: (Int) -> Float) = Path().apply {
    for (q in 0 until n) { val a = 2 * PI.toFloat() * q / n; val d = r(q); val x = 50f + d * sin(a); val y = 50f - d * cos(a); if (q == 0) moveTo(x, y) else lineTo(x, y) }
    close()
}

/** Where the clouds of [BubblePic.SPREAD] drift. */
private val SPREAD_WAYS = listOf(Offset(0f, 0f), Offset(-0.95f, -0.75f), Offset(0.95f, -0.6f), Offset(-0.85f, 0.85f), Offset(0.9f, 0.95f))

/** A flat cloud 50 wide around [x], [y]. */
private fun cloud(x: Float, y: Float) = Path().apply {
    fun puff(dx: Float, dy: Float, r: Float) = addOval(androidx.compose.ui.geometry.Rect(Offset(x + dx, y + dy), r))
    puff(-14f, 5f, 11f); puff(-3f, -5f, 14f); puff(13f, 3f, 12f)
    addRoundRect(androidx.compose.ui.geometry.RoundRect(x - 25f, y + 1f, x + 25f, y + 16f, CornerRadius(7.5f)))
}

/** Four copies behind each other, seen from the side with the first in front at the left: every step back gets more of what [pic] is about, [by] -1..1. */
private fun DrawScope.series(pic: BubblePic, by: Float, front: Color, ink: Color, line: Color) {
    val grow = when (pic) { BubblePic.PER_SIZE -> by; BubblePic.PER_SMALLER -> -by; else -> 0f }
    val gap = if (pic == BubblePic.PER_STEP) 3f + 17f * abs(by) else 16f
    val r0 = when { grow > 0f -> 20f - 9f * grow; pic == BubblePic.PER_TURN -> 16f; else -> 20f }
    val left = 50f - 1.5f * gap
    for (q in 3 downTo 0) {
        val x = left + q * gap; val c = androidx.compose.ui.graphics.lerp(front, ink, 0.2f * q)
        val r = (r0 * (1f + 0.25f * grow * q) * (if (grow > 0f) 1f + 0.12f * grow * q else 1f) * (if (pic == BubblePic.PER_DEPTH) 1f - 0.13f * by * q else 1f)).coerceAtLeast(2f)
        val y = if (pic == BubblePic.PER_DEPTH) 50f - (q - 1.5f) * 13f * by else 50f
        when (pic) {
            BubblePic.PER_BLUR -> soft(x, y, r, (q * 0.34f * abs(by)).coerceIn(0f, 1f), 0.95f, c)
            BubblePic.PER_TURN -> rotate(q * 28f * by, Offset(x, y)) { piece(x, y, r, c, line) }
            else -> {
                val a = if (pic == BubblePic.PER_FADE) 1f - 0.31f * q * abs(by) else 1f
                drawCircle(c, r, Offset(x, y), alpha = a); drawCircle(line, r, Offset(x, y), style = Stroke(3f), alpha = a)
            }
        }
    }
}

private val DASHES = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

/** The box as the slider: filled in [accent] from its bottom (from 0 where the range has one in it) up to [t], with a bright edge there. */
internal fun DrawScope.drawFill(t: Float, zero: Float, accent: Color, hue: Boolean) {
    val h = size.height; val y = h * (1f - t); val z = h * (1f - zero); val edge = 2.dp.toPx()
    if (hue) drawRect(Brush.verticalGradient((0..6).map { Color.hsv((360f - it * 60f) % 360f, 0.7f, 0.75f) }))
    else {
        drawRect(accent.copy(alpha = 0.5f), Offset(0f, min(y, z)), Size(size.width, abs(y - z)))
        if (zero > 0f) drawLine(accent.copy(alpha = 0.7f), Offset(0f, z), Offset(size.width, z), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())))
    }
    drawRect(if (hue) Color.White else accent, Offset(0f, (y - edge / 2).coerceIn(0f, h - edge)), Size(size.width, edge))
}

private val LIGHT_TONES = Color(0xFFFFD95E) to Color(0xFFFF9A3D)
private val MOTION_TONES = Color(0xFFFFB26B) to Color(0xFFFF6F91)
private val SIZE_TONES = Color(0xFF82C8FF) to Color(0xFFFFD35C)
private val FORM_TONES = Color(0xFF74E6B6) to Color(0xFF5FB0FF)
private val SOFT_TONES = Color(0xFFA5EAF7) to Color(0xFFB79CFF)
private val COUNT_TONES = Color(0xFFD9BEFF) to Color(0xFFFF7FC8)

/** The two colors of a picture by what it is about: light, movement, size, form, softness, how many. Null: gray (a thing with its shadow, clouds, a die, brightness itself). */
private fun tonesOf(pic: BubblePic): Pair<Color, Color>? = when (pic) {
    BubblePic.GLOW, BubblePic.SPARKLE, BubblePic.LEVEL, BubblePic.PLAIN -> LIGHT_TONES
    BubblePic.SPEED, BubblePic.TURNS, BubblePic.CYCLES, BubblePic.BOUNCE, BubblePic.FALL, BubblePic.TIME, BubblePic.SHAKE, BubblePic.REST, BubblePic.TRAIL -> MOTION_TONES
    BubblePic.SIZE, BubblePic.WIDTH, BubblePic.HEIGHT, BubblePic.LINE, BubblePic.LINE_LONG, BubblePic.SPACING, BubblePic.MOVE_X, BubblePic.MOVE_Y, BubblePic.PER_SIZE, BubblePic.PER_SMALLER, BubblePic.PER_STEP -> SIZE_TONES
    BubblePic.BEND, BubblePic.TWIST, BubblePic.WAVE, BubblePic.SQUISH, BubblePic.TILT, BubblePic.CORNERS, BubblePic.POINTS, BubblePic.DEPTH, BubblePic.OUTLINE, BubblePic.ANGLE, BubblePic.PER_TURN, BubblePic.PER_DEPTH, BubblePic.LAYERS -> FORM_TONES
    BubblePic.BLUR, BubblePic.OPACITY, BubblePic.FADE, BubblePic.RUNOUT, BubblePic.PER_BLUR, BubblePic.PER_FADE -> SOFT_TONES
    BubblePic.COPIES, BubblePic.DENSITY, BubblePic.CELLS, BubblePic.DASHES, BubblePic.STEPS, BubblePic.GRAIN -> COUNT_TONES
    else -> null
}

/** The picture of [pic] in the middle of the canvas: the element with a line in [line] around it, its shadow in [ink]; [plain]: what has no color of its own ([tonesOf]). */
internal fun DrawScope.drawBubble(pic: BubblePic, k: BubbleLook, plain: Color, ink: Color, line: Color) {
    // its colors: [front] for the thing itself, [mark] for what stands beside it (darker on a light ground)
    val tones = tonesOf(pic); val day = plain.luminance() < 0.5f
    fun tone(c: Color) = if (day) androidx.compose.ui.graphics.lerp(c, Color.Black, 0.38f) else c
    val front = tones?.let { tone(it.first) } ?: plain; val mark = tones?.let { tone(it.second) } ?: ink
    val s = min(size.width, size.height) / 100f
    translate((size.width - 100f * s) / 2, (size.height - 100f * s) / 2) { scale(s, s, Offset.Zero) {
        val a = k.angle * RAD; val t = k.t.coerceIn(0f, 1f)
        when (pic) {
            // a dial
            BubblePic.PLAIN -> {
                val box = Offset(14f, 18f); val wide = Size(72f, 72f); val turn = 270f
                drawArc(front.copy(alpha = 0.3f), 135f, turn, false, box, wide, style = Stroke(8f, cap = StrokeCap.Round))
                if (abs(t - k.zero) > 0.005f) drawArc(mark, 135f + turn * k.zero, turn * (t - k.zero), false, box, wide, style = Stroke(8f, cap = StrokeCap.Round))
                val at = (135f + turn * k.t) * RAD
                drawLine(front, Offset(50f, 54f), Offset(50f + 24f * cos(at), 54f + 24f * sin(at)), 7f, StrokeCap.Round); drawCircle(front, 7f, Offset(50f, 54f))
            }
            BubblePic.BLUR -> soft(50f, 50f, 34f, t, 1f, front)
            BubblePic.OPACITY -> {
                drawRoundRect(mark, Offset(16f, 16f), Size(68f, 68f), CornerRadius(14f), style = Stroke(3f, pathEffect = DASHES))
                drawRoundRect(front, Offset(16f, 16f), Size(68f, 68f), CornerRadius(14f), alpha = t)
            }
            BubblePic.SIZE -> {
                for (q in 0 until 4) rotate(q * 90f, Offset(50f, 50f)) { drawLine(mark, Offset(6f, 6f), Offset(24f, 6f), 5f, StrokeCap.Round); drawLine(mark, Offset(6f, 6f), Offset(6f, 24f), 5f, StrokeCap.Round) }
                piece(50f, 50f, (9f + 28f * k.t).coerceAtLeast(4f), front, line)
            }
            // upright planes in a row from left to right, one for each; the last one slides in
            BubblePic.COPIES -> {
                val many = copies(k); val n = kotlin.math.ceil(many - 0.02f).toInt()
                val gap = if (n > 1) min(16f, 60f / (n - 1)) else 0f; val left = 50f - ((many - 1f).coerceAtLeast(0f) * gap + 28f) / 2
                fun plane(x: Float) = Path().apply { moveTo(x, 34f); lineTo(x + 28f, 12f); lineTo(x + 28f, 68f); lineTo(x, 90f); close() }
                if (n < 1) drawPath(plane(36f), front.copy(alpha = 0.5f), style = Stroke(3f, pathEffect = DASHES))
                for (q in n - 1 downTo 0) {
                    val part = (many - q).coerceIn(0f, 1f); val body = plane(left + q * gap + (1f - part) * 14f)
                    drawPath(body, androidx.compose.ui.graphics.lerp(front, mark, if (n > 1) 0.75f * q / (n - 1) else 0f), alpha = part); drawPath(body, line, style = Stroke(3f, join = StrokeJoin.Round), alpha = part)
                }
            }
            BubblePic.SOFTER -> { for (q in 3 downTo 1) soft(26f + q * 17f, 50f, 24f, min(1f, 0.04f + t * q * 0.33f), 0.95f - 0.18f * q, ink); piece(26f, 50f, 20f, front, line) }
            BubblePic.SHRINKS -> { val u = up(k); val q = 1f - 0.8f * u * t; drawOval(ink, Offset(50f - 40f * q, 88f - 8f * q), Size(80f * q, 16f * q), alpha = 0.55f + 0.4f * (1f - u)); piece(50f, 54f - 24f * u, 24f, front, line) }
            BubblePic.DISTANCE -> { val q = 24f * k.t; soft(50f + q * cos(a), 50f + q * sin(a), 27f, 0.12f, 0.9f, ink); piece(50f - q * cos(a), 50f - q * sin(a), 24f, front, line) }
            BubblePic.ANGLE -> if (k.sun) {
                soft(50f + 17f * cos(a), 50f + 17f * sin(a), 24f, 0.2f, 0.9f, ink); piece(50f, 50f, 20f, front, line); sun(50f - 38f * cos(a), 50f - 38f * sin(a))
            } else {
                drawCircle(mark.copy(alpha = 0.4f), 42f, Offset(50f, 50f), style = Stroke(4f))
                val tip = Offset(50f + 36f * cos(a), 50f + 36f * sin(a))
                drawLine(front, Offset(50f - 26f * cos(a), 50f - 26f * sin(a)), tip, 8f, StrokeCap.Round)
                for (q in listOf(145f, -145f)) drawLine(front, tip, tip + Offset(cos(a + q * RAD), sin(a + q * RAD)) * 20f, 8f, StrokeCap.Round)
            }
            BubblePic.TURNS -> {
                val turn = k.t - k.zero
                val at = k.angle + 180f + k.time * 240f * turn
                val len = min(300f, abs(turn) / maxOf(k.zero, 1f - k.zero) * 280f)
                drawCircle(mark.copy(alpha = 0.4f), 40f, Offset(50f, 50f), style = Stroke(3f))
                if (len >= 1f) drawArc(mark, at - sign(turn) * 16f, -sign(turn) * len, false, Offset(10f, 10f), Size(80f, 80f), style = Stroke(6f, cap = StrokeCap.Round))
                if (k.sun) soft(50f - 14f * cos(at * RAD), 50f - 14f * sin(at * RAD), 23f, 0.2f, 0.85f, ink)
                rotate(if (k.sun) 0f else at, Offset(50f, 50f)) { piece(50f, 50f, 18f, front, line) }
                val x = 50f + 40f * cos(at * RAD); val y = 50f + 40f * sin(at * RAD)
                if (k.sun) sun(x, y) else drawCircle(mark, 9f, Offset(x, y))
            }
            BubblePic.MOVE_X, BubblePic.MOVE_Y -> rotate(if (pic == BubblePic.MOVE_X) 0f else -90f, Offset(50f, 50f)) {
                drawLine(mark.copy(alpha = 0.8f), Offset(8f, 50f), Offset(92f, 50f), 5f, StrokeCap.Round)
                for (q in listOf(-1f, 1f)) for (r in listOf(-1f, 1f)) drawLine(mark.copy(alpha = 0.8f), Offset(50f + q * 44f, 50f), Offset(50f + q * 32f, 50f + r * 13f), 5f, StrokeCap.Round)
                // a hexagon that points both ways
                val x = 30f + 40f * k.t
                val body = Path().apply { moveTo(x - 24f, 50f); lineTo(x - 12f, 32f); lineTo(x + 12f, 32f); lineTo(x + 24f, 50f); lineTo(x + 12f, 68f); lineTo(x - 12f, 68f); close() }
                drawPath(body, front); drawPath(body, line, style = Stroke(3f))
            }
            BubblePic.SQUISH -> { val q = (k.t - k.zero) * 16f; val w = 27f + q; val h = 27f - q; drawRoundRect(front, Offset(50f - w, 50f - h), Size(2 * w, 2 * h), CornerRadius(10f)) }
            BubblePic.GLOW -> {
                soft(50f, 50f, 26f + 14f * t, 1f, 0.7f * t, mark)
                for (q in 0 until 12) rotate(q * 30f, Offset(50f, 50f)) { drawLine(mark, Offset(50f, 21f), Offset(50f, 20f - 16f * t), 5f, StrokeCap.Round) }
                drawCircle(front, 22f, Offset(50f, 50f))
            }
            BubblePic.OUTLINE -> { val w = 3f + 17f * t; drawRoundRect(front, Offset(12f + w / 2, 12f + w / 2), Size(76f - w, 76f - w), CornerRadius(16f), style = Stroke(w)) }
            // the whole time as a bar from left to right: how much of it is lit; the time runs through it
            BubblePic.SPAN -> {
                val part = abs(k.v).coerceIn(0f, 1f); val x = 8f + 84f * part; val now = (k.time * 0.5f).let { it - kotlin.math.floor(it) }; val on = now < part
                drawRoundRect(front.copy(alpha = 0.22f), Offset(8f, 44f), Size(84f, 30f), CornerRadius(5f))
                if (part > 0.005f) {
                    drawRoundRect(SUN, Offset(8f, 44f), Size(x - 8f, 30f), CornerRadius(minOf(5f, (x - 8f) / 2)), alpha = if (on) 1f else 0.75f)
                    // its length, measured above it
                    for (e in listOf(8f, x)) drawLine(front, Offset(e, 22f), Offset(e, 36f), 4f, StrokeCap.Round)
                    drawLine(front, Offset(8f, 29f), Offset(x, 29f), 4f, StrokeCap.Round)
                }
                for (q in 0..4) drawLine(front.copy(alpha = 0.7f), Offset(8f + 21f * q, 80f), Offset(8f + 21f * q, if (q % 4 == 0) 92f else 87f), 3f, StrokeCap.Round)
                drawLine(line, Offset(8f + 84f * now, 40f), Offset(8f + 84f * now, 78f), 7f, StrokeCap.Round); drawLine(front, Offset(8f + 84f * now, 40f), Offset(8f + 84f * now, 78f), 3f, StrokeCap.Round)
            }
            // the same bar: it moves, then rests for its part of the time
            BubblePic.REST -> {
                val rest = abs(k.v).coerceIn(0f, 1f); val x = 92f - 84f * rest; val now = (k.time * 0.5f).let { it - kotlin.math.floor(it) }
                drawRoundRect(front.copy(alpha = 0.14f), Offset(8f, 24f), Size(84f, 50f), CornerRadius(5f))
                if (rest > 0.005f) drawRoundRect(mark.copy(alpha = 0.55f), Offset(x, 24f), Size(92f - x, 50f), CornerRadius(minOf(5f, (92f - x) / 2)))
                fun y(q: Float) = if (q < 1f - rest) 66f - 34f * sin(PI.toFloat() * q / (1f - rest)) else 66f
                drawPath(Path().apply { for (i in 0..60) { val q = i / 60f; if (i == 0) moveTo(8f, y(q)) else lineTo(8f + 84f * q, y(q)) } }, front.copy(alpha = 0.8f), style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(line, 9f, Offset(8f + 84f * now, y(now))); drawCircle(front, 7f, Offset(8f + 84f * now, y(now)))
                for (q in 0..4) drawLine(front.copy(alpha = 0.7f), Offset(8f + 21f * q, 80f), Offset(8f + 21f * q, if (q % 4 == 0) 92f else 87f), 3f, StrokeCap.Round)
            }
            // a line between two arrows that measure how thick it is
            BubblePic.LINE -> {
                val w = 3f + 33f * t; val y0 = 50f - w / 2; val y1 = 50f + w / 2
                drawLine(front, Offset(8f + w / 2, 50f), Offset(92f - w / 2, 50f), w, StrokeCap.Round)
                fun arrow(y: Float, s: Float) {
                    drawLine(mark, Offset(50f, y - 5f * s), Offset(50f, y - 22f * s), 4f, StrokeCap.Round)
                    drawLine(mark, Offset(50f, y - 5f * s), Offset(42f, y - 13f * s), 4f, StrokeCap.Round); drawLine(mark, Offset(50f, y - 5f * s), Offset(58f, y - 13f * s), 4f, StrokeCap.Round)
                }
                arrow(y0, 1f); arrow(y1, -1f)
            }
            // a line that gets longer, on a ruler
            BubblePic.LINE_LONG -> {
                val x = 14f + 76f * t.coerceIn(0f, 1.08f)
                drawLine(front, Offset(10f, 44f), Offset(x, 44f), 9f, StrokeCap.Round)
                for (q in 0..8) drawLine(mark, Offset(10f + 10f * q, if (q % 4 == 0) 64f else 70f), Offset(10f + 10f * q, 78f), 3f, StrokeCap.Round, alpha = if (10f + 10f * q <= x + 1f) 1f else 0.35f)
                for (e in listOf(10f, x)) drawLine(mark, Offset(e, 26f), Offset(e, 60f), 5f, StrokeCap.Round)
            }
            // light around a shape: yellow close to it, purple further out
            BubblePic.HALO -> {
                val v = t.coerceIn(0f, 1.1f); val r = 22f + 28f * v
                if (v > 0.01f) drawCircle(Brush.radialGradient(0f to HALO_IN, 0.42f to HALO_IN, 0.68f to HALO_OUT.copy(alpha = 0.75f), 1f to HALO_OUT.copy(alpha = 0f), center = Offset(50f, 50f), radius = r), r, Offset(50f, 50f), alpha = min(1f, 0.35f + 0.65f * v))
                piece(50f, 50f, 15f, front, line)
            }
            BubblePic.POINTS -> { val n = (if (k.whole) k.v.roundToInt() else 3 + (t * 9).roundToInt()).coerceIn(3, 16); drawPath(round(2 * n) { q -> if (q % 2 == 0) 46f else if (n < 5) 22f else 30f }, front) }
            BubblePic.DEPTH -> drawPath(round(16) { q -> if (q % 2 == 0) 46f else 44f - 28f * t }, front)
            BubblePic.SHADOW -> { soft(50f + 14f * t, 50f + 14f * t, 30f, 0.3f, 0.95f, ink); piece(50f - 9f * t, 50f - 9f * t, 25f, front, line) }
            BubblePic.VIVID -> {
                // a drop that takes on color
                val drop = Path().apply { moveTo(50f, 4f); cubicTo(58f, 22f, 86f, 40f, 86f, 62f); arcTo(androidx.compose.ui.geometry.Rect(14f, 26f, 86f, 98f), 0f, 180f, false); cubicTo(14f, 40f, 42f, 22f, 50f, 4f); close() }
                drawPath(drop, Color.hsv(330f, 0.85f * t, 0.65f + 0.3f * t)); drawPath(drop, plain, style = Stroke(4f))
            }
            // a disc with a wavy, a jagged rim
            BubblePic.WAVE -> drawPath(round(96) { q -> 35f + 11f * t * sin(q / 96f * 16 * PI.toFloat()) }, front, style = Stroke(7f, join = StrokeJoin.Round))
            BubblePic.SHAKE -> drawPath(round(28) { q -> 35f + (if (q % 2 == 0) 1f else -1f) * 12f * t * (0.4f + (q * 7 % 5) * 0.15f) }, front, style = Stroke(7f, join = StrokeJoin.Miter))
            BubblePic.SPEED -> {
                val fast = abs(k.t - k.zero) / maxOf(k.zero, 1f - k.zero)
                rotate(if (k.t < k.zero) 180f else 0f, Offset(50f, 50f)) {
                    for ((n, y) in listOf(32f, 50f, 68f).withIndex()) drawLine(mark, Offset(40f, y), Offset(39f - (if (n == 1) 36f else 24f) * fast, y), 6f, StrokeCap.Round, alpha = 0.35f + 0.6f * fast.coerceAtMost(1f))
                    drawPath(Path().apply { moveTo(46f, 22f); lineTo(92f, 50f); lineTo(46f, 78f); close() }, front)
                }
            }
            BubblePic.HEIGHT, BubblePic.WIDTH -> rotate(if (pic == BubblePic.HEIGHT) 0f else 90f, Offset(50f, 50f)) {
                val h = 20f + 62f * t
                if (pic == BubblePic.HEIGHT) { drawLine(mark.copy(alpha = 0.6f), Offset(14f, 94f), Offset(86f, 94f), 5f, StrokeCap.Round); drawRoundRect(front, Offset(26f, 88f - h), Size(30f, h), CornerRadius(6f)) }
                else drawRoundRect(front, Offset(26f, 50f - h / 2), Size(30f, h), CornerRadius(6f))
                val top = if (pic == BubblePic.HEIGHT) 88f - h else 50f - h / 2; val low = top + h
                drawLine(mark, Offset(74f, top + 3f), Offset(74f, low - 3f), 4f)
                for (y in listOf(top + 2f, low - 2f)) drawLine(mark, Offset(65f, y), Offset(83f, y), 5f, StrokeCap.Round)
            }
            BubblePic.TILT -> { drawLine(mark.copy(alpha = 0.7f), Offset(10f, 90f), Offset(90f, 90f), 5f, StrokeCap.Round); rotate((k.t - k.zero) * 50f, Offset(50f, 86f)) { drawRoundRect(front, Offset(33f, 14f), Size(34f, 72f), CornerRadius(8f)) } }
            BubblePic.TWIST -> for (arm in 0 until 3) drawPath(Path().apply {
                for (q in 0..24) { val b = arm * 120f * RAD + (k.t - k.zero) * 5f * q / 24f; val d = 6f + 36f * q / 24f; val x = 50f + d * cos(b); val y = 50f + d * sin(b); if (q == 0) moveTo(x, y) else lineTo(x, y) }
            }, androidx.compose.ui.graphics.lerp(front, mark, arm / 2f), style = Stroke(9f, cap = StrokeCap.Round))
            BubblePic.CONTRAST -> {
                val gray = Color(0xFF808080)
                drawCircle(androidx.compose.ui.graphics.lerp(gray, Color.Black, t), 38f, Offset(50f, 50f)); drawArc(androidx.compose.ui.graphics.lerp(gray, Color.White, t), -90f, 180f, true, Offset(12f, 12f), Size(76f, 76f)); drawCircle(front, 38f, Offset(50f, 50f), style = Stroke(5f))
            }
            BubblePic.DENSITY -> for (q in 0 until (2 + 23 * t).roundToInt()) { val n = q * 7 % 25; drawCircle(if (n % 2 == 0) front else mark, 7f, Offset(14f + 18f * (n % 5), 14f + 18f * (n / 5))) }
            BubblePic.GRAIN -> { drawRoundRect(front.copy(alpha = 0.25f), Offset(10f, 10f), Size(80f, 80f), CornerRadius(14f)); for (q in 0 until (4 + 86 * t).roundToInt()) { val x = q * 0.754878f % 1f * 72f; val y = q * 0.569840f % 1f * 71f; drawRect(if (q % 3 == 0) mark else front, Offset(13f + x, 14f + y), Size(5f, 5f)) } }
            BubblePic.VIGNETTE -> drawRoundRect(Brush.radialGradient(0f to front, (0.95f - 0.75f * t) to front, 1f to androidx.compose.ui.graphics.lerp(front, Color.Black, 0.9f * t), center = Offset(50f, 50f), radius = 54f), Offset(10f, 10f), Size(80f, 80f), CornerRadius(12f))
            BubblePic.CORNERS -> { drawRect(mark.copy(alpha = 0.8f), Offset(12f, 12f), Size(76f, 76f), style = Stroke(3f, pathEffect = DASHES)); drawRoundRect(front, Offset(12f, 12f), Size(76f, 76f), CornerRadius(38f * t)) }
            // solid at its start, then a gradient that runs out further the longer it is
            BubblePic.RUNOUT -> {
                val far = 26f + 66f * k.t.coerceIn(0f, 1f)
                drawRoundRect(front.copy(alpha = 0.35f), Offset(10f, 30f), Size(82f, 40f), CornerRadius(5f), style = Stroke(2f, pathEffect = DASHES))
                drawRoundRect(Brush.horizontalGradient(0f to front, 0.12f to front, 1f to mark.copy(alpha = 0f), startX = 10f, endX = far), Offset(10f, 30f), Size(far - 10f, 40f), CornerRadius(5f))
                drawLine(mark, Offset(10f, 24f), Offset(10f, 76f), 5f, StrokeCap.Round)
            }
            BubblePic.TRAIL -> {
                val far = 64f * t
                drawPath(Path().apply { moveTo(74f - far, 50f); lineTo(74f, 32f); lineTo(74f, 68f); close() }, Brush.horizontalGradient(listOf(mark.copy(alpha = 0f), mark.copy(alpha = 0.9f)), startX = 73f - far, endX = 74f)); drawCircle(front, 18f, Offset(74f, 50f))
            }
            BubblePic.DASHES -> { val on = 5f + 17f * t; for (y in listOf(26f, 50f, 74f)) { var x = 8f; while (x < 92f) { drawLine(if (y == 50f) mark else front, Offset(x, y), Offset(min(92f, x + on), y), 10f); x += on + 9f } } }
            BubblePic.TIME -> { drawCircle(front, 38f, Offset(50f, 50f), style = Stroke(6f)); val b = (k.t * 360f - 90f) * RAD; if (t > 0.005f) drawArc(mark, -90f, 360f * t, true, Offset(21f, 21f), Size(58f, 58f), alpha = 0.8f); drawLine(front, Offset(50f, 50f), Offset(50f + 27f * cos(b), 50f + 27f * sin(b)), 7f, StrokeCap.Round) }
            BubblePic.BOUNCE -> {
                val h = 62f * t
                drawLine(mark.copy(alpha = 0.6f), Offset(10f, 92f), Offset(90f, 92f), 5f, StrokeCap.Round)
                drawPath(Path().apply { moveTo(14f, 86f); quadraticTo(32f, 86f - 2f * h * 0.85f, 50f, 86f); quadraticTo(66f, 86f - 1.1f * h, 82f, 86f) }, mark, style = Stroke(4f, pathEffect = DASHES)); drawCircle(front, 13f, Offset(32f, 74f - 0.8f * h))
            }
            BubblePic.SPACING -> { val g = 10f + 22f * t; for (q in -1..1) drawRoundRect(if (q == 0) mark else front, Offset(50f + q * g * 1.05f - 5f, 18f), Size(10f, 64f), CornerRadius(4f)) }
            BubblePic.FADE -> drawRoundRect(Brush.horizontalGradient(0f to front, (1f - t).coerceIn(0f, 0.98f) to front, 1f to mark.copy(alpha = 1f - t), startX = 10f, endX = 90f), Offset(10f, 22f), Size(80f, 56f), CornerRadius(12f))
            BubblePic.COLORS -> for (q in 0 until 5) drawRoundRect(Color.hsv((210f + (q - 2) * 72f * t + 360f) % 360f, 0.75f, 0.95f), Offset(9f + 17f * q, 16f), Size(14f, 68f), CornerRadius(5f))
            BubblePic.SPARKLE -> for ((q, at) in listOf(Offset(40f, 44f), Offset(78f, 24f), Offset(76f, 76f), Offset(18f, 80f), Offset(14f, 14f)).withIndex()) {
                val w = (if (q == 0) 34f else 19f) * (t * 5f - q + (if (q == 0) 0.4f else 0f)).coerceIn(0f, 1f)
                if (w > 0f) drawPath(Path().apply { moveTo(at.x, at.y - w); quadraticTo(at.x, at.y, at.x + w, at.y); quadraticTo(at.x, at.y, at.x, at.y + w); quadraticTo(at.x, at.y, at.x - w, at.y); quadraticTo(at.x, at.y, at.x, at.y - w) }, if (q % 2 == 0) front else mark)
            }
            BubblePic.LEVEL -> {
                val y = 88f - 76f * t
                for ((q, h) in listOf(34f, 62f, 46f, 74f).withIndex()) { drawRect(front.copy(alpha = 0.35f), Offset(12f + 20f * q, 90f - h), Size(15f, h)); if (90f - h < y) drawRect(front, Offset(12f + 20f * q, 90f - h), Size(15f, min(h, y - 90f + h))) }
                drawLine(mark, Offset(4f, y), Offset(96f, y), 5f, StrokeCap.Round)
            }
            BubblePic.FALL -> {
                val y = 18f + 50f * t
                for (x in listOf(36f, 50f, 64f)) drawLine(mark, Offset(x, 6f), Offset(x, maxOf(6f, y - 22f)), 5f, StrokeCap.Round, alpha = 0.6f)
                drawCircle(front, 16f, Offset(50f, y)); drawLine(mark.copy(alpha = 0.5f), Offset(10f, 92f), Offset(90f, 92f), 5f, StrokeCap.Round)
            }
            // a die: other pips for every number
            BubblePic.SEED -> {
                val n = if (k.whole || k.v > 1f) abs(k.v.roundToInt()) else (t * 60).roundToInt()
                rotate(n * 37f % 40f - 20f, Offset(50f, 50f)) {
                    drawRoundRect(front, Offset(18f, 18f), Size(64f, 64f), CornerRadius(14f))
                    val pips = n % 6 + 1; val far = 17f
                    fun pip(x: Int, y: Int) = drawCircle(line, 6.5f, Offset(50f + x * far, 50f + y * far))
                    if (pips % 2 == 1) pip(0, 0)
                    if (pips >= 2) { pip(-1, -1); pip(1, 1) }
                    if (pips >= 4) { pip(1, -1); pip(-1, 1) }
                    if (pips == 6) { pip(-1, 0); pip(1, 0) }
                }
            }
            // once around, with a beat for each time
            BubblePic.CYCLES -> {
                val n = (if (k.whole) abs(k.v.roundToInt()) else (t * 8).roundToInt()).coerceIn(0, 12)
                drawArc(front, -60f, 300f, false, Offset(10f, 10f), Size(80f, 80f), style = Stroke(6f, cap = StrokeCap.Round))
                val tip = Offset(50f + 40f * cos(240f * RAD), 50f + 40f * sin(240f * RAD))
                drawPath(Path().apply { moveTo(tip.x + 17f, tip.y - 3f); lineTo(tip.x - 6f, tip.y - 11f); lineTo(tip.x + 3f, tip.y + 13f); close() }, front)
                for (q in 0 until n) { val b = (q * 360f / n - 90f) * RAD; drawCircle(mark, if (n > 8) 4.5f else 6f, Offset(50f + 22f * cos(b), 50f + 22f * sin(b))) }
            }
            BubblePic.STEPS -> { val n = (if (k.whole) k.v.roundToInt() else 1 + (t * 7).roundToInt()).coerceIn(1, 10); for (q in 0 until n) { val h = 76f * (q + 1) / n; drawRect(androidx.compose.ui.graphics.lerp(mark, front, if (n > 1) q / (n - 1f) else 1f), Offset(12f + 76f * q / n, 88f - h), Size(76f / n + 0.5f, h)) } }
            BubblePic.CELLS -> { val n = 2 + (t * 5).roundToInt(); val w = 80f / n; for (x in 0 until n) for (y in 0 until n) if ((x + y) % 2 == 0) drawRoundRect(front, Offset(10f + x * w, 10f + y * w), Size(w, w), CornerRadius(w * 0.15f)) else drawRoundRect(mark.copy(alpha = 0.6f), Offset(10f + x * w, 10f + y * w), Size(w, w), CornerRadius(w * 0.15f)) }
            // five flat clouds on top of each other, each adding a fifth of the brightness: white together, dim where they drifted apart
            BubblePic.SPREAD -> {
                val light = front.luminance() > 0.5f
                for ((q, way) in SPREAD_WAYS.withIndex()) {
                    val x = 50f + (way.x * 24f + 1.5f * sin(k.time * 2f + q)) * k.t; val y = 52f + way.y * 24f * k.t
                    // (dark on a light ground: adding would not show)
                    drawPath(cloud(x, y), front, alpha = if (light) 0.2f else 0.35f, blendMode = if (light) BlendMode.Plus else BlendMode.SrcOver)
                }
            }
            // a cube with the light from the top left: evenly gray first, then its top and left get lit and its right falls into the dark
            BubblePic.SHADE -> {
                val gray = Color(0xFF8C8C92)
                fun face(c: Color, at: List<Offset>) = Path().apply { at.forEachIndexed { q, o -> if (q == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }; close() }.let { drawPath(it, c); drawPath(it, line, style = Stroke(2.5f, join = StrokeJoin.Round)) }
                val mid = Offset(50f, 50f); val top = Offset(50f, 6f); val low = Offset(50f, 94f)
                val l1 = Offset(11f, 28f); val l2 = Offset(11f, 72f); val r1 = Offset(89f, 28f); val r2 = Offset(89f, 72f)
                fun mix(to: Color, q: Float) = androidx.compose.ui.graphics.lerp(gray, to, q * t)
                face(mix(Color.White, 1f), listOf(top, r1, mid, l1)); face(mix(Color.White, 0.6f), listOf(l1, mid, low, l2)); face(mix(Color(0xFF101014), 1f), listOf(mid, r1, r2, low))
            }
            // two upright lines that bend outward to the left and right (below 0: inward)
            BubblePic.BEND -> {
                val out = 46f * (k.t - k.zero) / maxOf(k.zero, 1f - k.zero)
                for (q in listOf(-1f, 1f)) {
                    val x = 50f + q * (if (k.zero > 0f) 26f else 18f)
                    drawLine(mark.copy(alpha = 0.7f), Offset(x, 8f), Offset(x, 92f), 3f, pathEffect = DASHES)
                    drawPath(Path().apply { moveTo(x, 8f); quadraticTo(x + q * out, 50f, x, 92f) }, front, style = Stroke(9f, cap = StrokeCap.Round))
                }
            }
            BubblePic.PER_SIZE, BubblePic.PER_SMALLER, BubblePic.PER_BLUR, BubblePic.PER_FADE, BubblePic.PER_TURN, BubblePic.PER_STEP, BubblePic.PER_DEPTH ->
                series(pic, (k.t - k.zero) / maxOf(k.zero, 1f - k.zero), front, mark, line)
            // sheets above each other
            BubblePic.LAYERS -> for (q in 2 downTo 0) {
                val y = 50f + (q - 1) * (5f + 21f * abs(k.t))
                val sheet = Path().apply { moveTo(50f, y - 19f); lineTo(92f, y); lineTo(50f, y + 19f); lineTo(8f, y); close() }
                drawPath(sheet, if (q == 0) front else mark, alpha = 1f - 0.18f * q); drawPath(sheet, line, style = Stroke(3f))
            }
            BubblePic.HUE -> { drawCircle(Color.hsv(((k.v % 360f) + 360f) % 360f, 0.85f, 0.95f), 32f, Offset(50f, 50f)); drawCircle(Color.White, 32f, Offset(50f, 50f), style = Stroke(6f)) }
        }
    } }
}
