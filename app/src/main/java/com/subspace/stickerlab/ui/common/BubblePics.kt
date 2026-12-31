package com.subspace.stickerlab.ui.common

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/** What a [BubbleSlider] is a small picture of: a disc with the number in it, and what the value does to what is behind it. */
enum class BubblePic { PLAIN, BLUR, OPACITY, SIZE, COPIES, SOFTER, SHRINKS, DISTANCE, ANGLE, TURNS, HUE }

private val PIC_WORDS = listOf(
    BubblePic.SHRINKS to Regex("shrinks while"),
    BubblePic.SOFTER to Regex("softer further"),
    BubblePic.TURNS to Regex("(turn|spin|rotat|orbit|circle|speed|moves|scroll).*/ loop|^speed$|^spin$"),
    BubblePic.BLUR to Regex("blur|soft|feather|falloff"),
    BubblePic.OPACITY to Regex("darkness|opacity|strength|see-through|transparen|intensity"),
    BubblePic.COPIES to Regex("^(shadows|copies|lines|layers|echoes|count|number|rings)$|how many|number of|copies"),
    BubblePic.SIZE to Regex("size|scale|zoom|radius|width|thick"),
    BubblePic.DISTANCE to Regex("distance|offset|spacing|\\bgap\\b|shift"),
)

/** The picture for a value, by its name and how its number is written. */
fun bubblePicOf(label: String, format: String = ""): BubblePic {
    val l = label.trim().lowercase()
    if (format.contains("°")) return if (Regex("\\bhue\\b").containsMatchIn(l)) BubblePic.HUE else BubblePic.ANGLE
    if (l.startsWith("time ")) return BubblePic.PLAIN
    return PIC_WORDS.firstOrNull { it.second.containsMatchIn(l) }?.first ?: BubblePic.PLAIN
}

private val SHORT = mapOf(
    "Shadow size" to "Size", "Softer further away" to "Softer", "Shrinks while the element is up" to "Shrinks", "Light turns / loop" to "Turns",
    "Bends up a wall" to "Up a wall", "Pattern size" to "Pattern", "Shadow color" to "Shadow", "Last shadow's color (see-through = same)" to "Last one",
    "Gradient from" to "From", "Gradient middle (see-through = none)" to "Middle", "Gradient to" to "To", "Gradient angle" to "Angle", "Gradient repeats" to "Repeats",
    "Gradient moves / loop" to "Moves", "Gradient strength" to "Strength",
)

/** A name short enough for under a bubble: without what stands in brackets behind it. */
internal fun bubbleName(label: String): String = SHORT[label] ?: label.substringBefore(" (").substringBefore(" / loop").removeSuffix(" color").ifBlank { label }

/** Where the number's disc stands in a picture of 100 x 100, and how large it is. */
internal class BubbleSpot(val x: Float, val y: Float, val r: Float)

/** [sun]: an angle is where light comes from, else simply a direction. [t]: the value 0..1 of its range, [v] itself, [angle] (degrees) of the same effect when it has one, [time] in seconds, [lift] 0..1. */
internal class BubbleLook(val t: Float, val v: Float, val zero: Float, val whole: Boolean, val angle: Float, val time: Float, val lift: Float, val sun: Boolean = false)

private const val RAD = (PI / 180).toFloat()
private val SUN = Color(0xFFFFD35C)

internal fun bubbleSpot(pic: BubblePic, k: BubbleLook): BubbleSpot = when (pic) {
    BubblePic.PLAIN -> BubbleSpot(50f, 50f, 38f)
    BubblePic.BLUR, BubblePic.OPACITY -> BubbleSpot(39f, 45f, 33f)
    BubblePic.SIZE -> BubbleSpot(50f, 50f, 31f)
    BubblePic.COPIES -> if (copies(k) > 1) BubbleSpot(35f, 42f, 32f) else BubbleSpot(39f, 45f, 33f)
    BubblePic.SOFTER -> BubbleSpot(35f, 44f, 32f)
    BubblePic.SHRINKS -> BubbleSpot(50f, 48f - 8f * up(k), 31f)
    BubblePic.DISTANCE -> { val q = 19f * k.t; BubbleSpot(50f - q * cos(k.angle * RAD), 50f - q * sin(k.angle * RAD), 30f) }
    BubblePic.ANGLE, BubblePic.TURNS -> BubbleSpot(50f, 50f, 29f)
    BubblePic.HUE -> BubbleSpot(50f, 50f, 34f)
}

private fun up(k: BubbleLook) = if (k.t > 0f) k.lift else 0.5f
private fun copies(k: BubbleLook) = (if (k.whole) k.v.roundToInt() else 1 + (k.t * 5).roundToInt()).coerceIn(1, 6)

/** A disc whose edge is soft by [b] (0..1). */
private fun DrawScope.soft(x: Float, y: Float, r: Float, b: Float, a: Float, c: Color) {
    val big = r * (1f + 0.55f * b)
    if (big <= 0f || a <= 0f) return
    val core = ((1f - b).coerceAtLeast(0f) * r / big).coerceIn(0f, 0.99f)
    drawCircle(Brush.radialGradient(0f to c, core to c, 1f to c.copy(alpha = if (b < 0.02f) c.alpha else 0f), center = Offset(x, y), radius = big), big, Offset(x, y), alpha = a.coerceIn(0f, 1f))
}

private fun DrawScope.sun(x: Float, y: Float) {
    drawCircle(SUN, 5.5f, Offset(x, y))
    for (i in 0 until 8) { val a = i * 45 * RAD; drawLine(SUN, Offset(x + 8f * cos(a), y + 8f * sin(a)), Offset(x + 11f * cos(a), y + 11f * sin(a)), 2.4f, StrokeCap.Round) }
}

/** Which way [a] (radians) goes, from the disc out. */
private fun DrawScope.pointer(a: Float, c: Color) {
    drawLine(c, Offset(50f + 30f * cos(a), 50f + 30f * sin(a)), Offset(50f + 42f * cos(a), 50f + 42f * sin(a)), 4f, StrokeCap.Round)
    drawCircle(Color.White, 5.5f, Offset(50f + 42f * cos(a), 50f + 42f * sin(a)))
}

/** The picture of [pic] on the whole canvas: behind the disc in [ink], the disc filled with [accent] up to the value ([lean]: how the liquid's top is tilted). */
internal fun DrawScope.drawBubble(pic: BubblePic, k: BubbleLook, accent: Color, ink: Color, disc: Color, lean: Float) {
    val s = min(size.width, size.height) / 100f
    val spot = bubbleSpot(pic, k)
    scale(s, s, Offset.Zero) {
        val a = k.angle * RAD
        when (pic) {
            BubblePic.PLAIN -> {}
            BubblePic.BLUR -> soft(63f, 59f, 33f, k.t, 0.95f, ink)
            BubblePic.OPACITY -> {
                drawCircle(ink.copy(alpha = 0.7f), 31f, Offset(63f, 59f), style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 5f))))
                soft(63f, 59f, 32f, 0f, k.t, ink)
            }
            BubblePic.SIZE -> soft(50f, 50f, 15f + 30f * k.t, 0.1f, 0.8f, ink)
            BubblePic.COPIES -> {
                val n = copies(k)
                if (n == 1) soft(61f, 58f, 32f, 0.1f, 0.85f, ink)
                else for (q in n downTo 1) soft(spot.x + q * 34f / n, spot.y + q * 18f / n, 31f - q * 3f / n, 0.06f, 0.35f + 0.5f * (1f - q / n.toFloat()), ink)
            }
            BubblePic.SOFTER -> for (q in 3 downTo 1) soft(spot.x + q * 13f, spot.y + q * 5f, 30f - 2f * q, min(1f, 0.04f + k.t * q * 0.33f), 0.9f - 0.17f * q, ink)
            BubblePic.SHRINKS -> { val u = up(k); val q = 1f - 0.8f * u * k.t; drawOval(ink.copy(alpha = 0.5f + 0.4f * (1f - u)), Offset(50f - 38f * q, 85f - 7f * q), Size(76f * q, 14f * q)) }
            BubblePic.DISTANCE -> { val q = 19f * k.t; soft(50f + q * cos(a), 50f + q * sin(a), 30f, 0.12f, 0.85f, ink) }
            BubblePic.ANGLE -> { if (k.sun) soft(50f + 13f * cos(a), 50f + 13f * sin(a), 29f, 0.2f, 0.9f, ink); drawCircle(ink.copy(alpha = 0.3f), 42f, Offset(50f, 50f), style = Stroke(1.5f)) }
            BubblePic.TURNS -> {
                val turn = k.t - k.zero
                val at = k.angle + 180f + k.time * 240f * turn
                if (k.sun) soft(50f - 12f * cos(at * RAD), 50f - 12f * sin(at * RAD), 29f, 0.2f, 0.8f, ink)
                val len = min(300f, abs(turn) / maxOf(k.zero, 1f - k.zero) * 280f)
                if (len < 1f) drawCircle(ink.copy(alpha = 0.3f), 41f, Offset(50f, 50f), style = Stroke(1.5f))
                else drawArc(ink.copy(alpha = 0.75f), at - sign(turn) * 16f, -sign(turn) * len, false, Offset(9f, 9f), Size(82f, 82f), style = Stroke(4f, cap = StrokeCap.Round))
            }
            BubblePic.HUE -> for (i in 0 until 24) drawArc(Color.hsv(i * 15f, 0.75f, 1f), i * 15f - 90f, 16f, false, Offset(5f, 5f), Size(90f, 90f), style = Stroke(9f))
        }
        val c = Offset(spot.x, spot.y); val r = spot.r
        drawCircle(disc, r, c)
        if (pic == BubblePic.HUE) drawCircle(accent.copy(alpha = 0.72f), r, c)
        else clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }) {
            val z = r - 2f * r * k.t
            val edge = k.t < 0.005f || k.t > 0.995f
            val l = if (edge) 0f else lean
            val wave = if (k.t in 0.02f..0.98f) 2f + abs(l) * 0.25f else 0f
            drawPath(Path().apply {
                moveTo(c.x - r, c.y + z - l)
                quadraticTo(c.x - r / 2, c.y + z - l / 2 - wave, c.x, c.y + z); quadraticTo(c.x + r / 2, c.y + z + l / 2 + wave, c.x + r, c.y + z + l)
                lineTo(c.x + r, c.y + r + 1f); lineTo(c.x - r, c.y + r + 1f); close()
            }, accent.copy(alpha = 0.72f))
        }
        drawCircle(if (pic == BubblePic.HUE) Color.White.copy(alpha = 0.5f) else accent, r, c, style = Stroke(2.5f))
        when (pic) {
            // (smaller than the number's disc: its edge on top of it)
            BubblePic.SIZE -> (15f + 30f * k.t).let { q -> if (q < r) drawCircle(Color.White.copy(alpha = 0.75f), q, c, style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)))) }
            BubblePic.ANGLE -> if (k.sun) sun(50f - 39f * cos(a), 50f - 39f * sin(a)) else pointer(a, accent)
            BubblePic.TURNS -> { val at = (k.angle + 180f + k.time * 240f * (k.t - k.zero)) * RAD; if (k.sun) sun(50f + 39f * cos(at), 50f + 39f * sin(at)) else pointer(at, accent) }
            BubblePic.HUE -> rotate(k.v, Offset(50f, 50f)) { drawCircle(Color.White, 6.5f, Offset(50f, 5f)); drawCircle(Color.Black, 6.5f, Offset(50f, 5f), style = Stroke(2f)) }
            else -> {}
        }
    }
}
