package com.subspace.stickerlab.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Icons for what the options of a choice say: sides, directions, orders, motions, patterns, fills, colors. The same word
 * has the same icon in every effect; what a word means can hang on the others beside it ("Left": a side or a way to go).
 */
internal object ChoiceWords {
    /** The icons of [options] (null = none: it keeps its name), or null when too few have one to be worth it. [shape]: that of a word that is a shape's name. */
    fun of(key: String, options: List<String>, shape: (String) -> ChoiceIcon? = { null }): List<ChoiceIcon?>? {
        val words = options.map(::plain)
        if (options.size < 2 || options.any { it.length <= 2 && it.lowercase() !in setOf("up", "in") }) return null
        val names = words.map { name(it, key, words) }
        // (two that would look the same: the second one keeps its name)
        val icons = names.mapIndexed { i, n -> if (n == null) shape(options[i]) else n.takeIf { names.indexOf(n) == i }?.let(::draw) }
        val without = icons.count { it == null }
        return icons.takeIf { without == 0 || options.size >= 3 && without <= maxOf(1, options.size / 4) }
    }

    /** A die: any of them. */
    val random: ChoiceIcon by lazy { draw("random") }

    private fun plain(s: String) = s.lowercase().replace(Regex("\\s*\\([^)]*\\)"), "").replace("counter-clockwise", "counterclockwise").replace(" + ", " and ").replace(" → ", " to ").trim()

    /** What picture [w] has: a key of [DRAWN], or "!" and what [draw] makes itself. */
    private fun name(w: String, key: String, all: List<String>): String? {
        // a way to go, not a side: beside "up" and "down", or where the setting is a direction
        val go = "up" in all || "down" in all || "to the right" in all || key in setOf("dir", "direction", "way", "flow")
        if (go) when (w) { "left", "to the left", "leftward" -> return "go left"; "right", "to the right", "rightward" -> return "go right"; "top" -> return "side top"; "bottom" -> return "side bottom" }
        if (w == "both" && "left" in all) return "side left and right"
        if (w == "both" && "top" in all) return "side top and bottom"
        if (w == "both" || w == "both ways" && ("sideways" in all || "horizontal" in all) || w == "all around" && "sideways" in all) return "every way"
        if (w == "circle" && key == "path") return "in circles"
        if (setOf("round", "square").all { it in all } && ("cut" in all || key.startsWith("corner")) && all.size <= 3) return "corner $w".takeIf { it in DRAWN }
        if (w == "diagonal" && "left to right" !in all && "from the center" !in all) return "diagonal line"
        if (w == "as they are" && "hard beam" in all) return "beam as it is"
        if (w == "as they are" && "through the rainbow" in all) return "own colors"
        if (w == "backward" && "straight on" in all) return "backward in time"
        if ("window" in all && "dots" in all) when (w) { "round" -> return "filled"; "ring" -> return "one ring" }
        if (w == "across") return if ("down" in all) "go right" else "sideways"
        SAME[w]?.let { return it }
        if (w in DRAWN || w in MADE) return w
        color(w)?.let { return "!$w" }
        val bare = listOf("from the ", "on the ", "at the ", "in the ", "to the ", "the ", "from ").firstOrNull { w.startsWith(it) }?.let { w.removePrefix(it) } ?: w
        return "side $bare".takeIf { it in DRAWN }
    }

    // ---- colors

    private val COLORS = mapOf(
        "red" to 0xFFFF4040, "green" to 0xFF43D15A, "blue" to 0xFF3D7BFF, "cyan" to 0xFF2EE6F0, "magenta" to 0xFFFF3DE0, "yellow" to 0xFFFFE03A, "orange" to 0xFFFF9330, "purple" to 0xFF9A4DFF,
        "violet" to 0xFF8A5CFF, "pink" to 0xFFFF8AC0, "gold" to 0xFFE8B93A, "golden" to 0xFFE8B93A, "silver" to 0xFFC9D0DA, "copper" to 0xFFD07A45, "bronze" to 0xFFB07A3A, "rose gold" to 0xFFEBA99A,
        "blue steel" to 0xFF7E9BC4, "black" to 0xFF000000, "white" to 0xFFFFFFFF, "gray" to 0xFF8C8C8C, "amber" to 0xFFFFB31A, "warm" to 0xFFFF9A4A, "cool" to 0xFF5FB4FF, "sepia" to 0xFFB08A5A, "rose" to 0xFFF08AA5,
        "light" to 0xFFFFFFFF, "dark" to 0xFF000000, "warm hues" to 0xFFFF9A4A, "cool hues" to 0xFF5FB4FF, "crimson" to 0xFFC8143C, "cold blue" to 0xFF6AA0E0, "acid green" to 0xFFB6FF1A, "night blue" to 0xFF2A3C80,
    )
    private fun color(w: String): List<Color>? = w.split(" and ", " / ").map { COLORS[it.trim()] ?: return null }.map { Color(it) }
    private val HUES = List(7) { Color.hsv(it * 60f % 360f, 0.75f, 1f) }

    private val MADE = setOf("own colors", "gradient around", "gradient down", "gradient across", "gradient diagonal", "gradient from center", "rainbow around", "rainbow across", "one color", "two colors", "three in turn", "none", "what is there", "keyed area", "a chosen element", "brightness")

    private fun icon(v: ImageVector) = ChoiceIcon { Icon(v, null, Modifier.size(20.dp), tint = it) }
    /** A gradient over the whole button. */
    private fun box(brush: (Size, Color) -> Brush) = canvas(brush) { c -> drawRoundRect(brush(size, c), Offset(3f, 3f), Size(18f, 18f), androidx.compose.ui.geometry.CornerRadius(3f)) }
    private fun middle(s: Size) = Offset(s.width / 2, s.height / 2)
    /** [colors] beside each other with hard edges. */
    private fun side(colors: List<Color>) = { _: Size, _: Color -> Brush.horizontalGradient(*colors.flatMapIndexed { i, c -> listOf(i / colors.size.toFloat() to c, (i + 1) / colors.size.toFloat() to c) }.toTypedArray()) }
    private fun pie(colors: List<Color>?, share: (Int) -> Float = { 1f }, n: Int = colors?.size ?: 1) = canvas(colors?.let(::side)) { c ->
        for (i in 0 until n) drawArc(colors?.get(i) ?: c.copy(alpha = c.alpha * share(i)), (if (n == 2) 90f else -90f) + 360f * i / n, 360f / n, true, Offset(3.5f, 3.5f), Size(17f, 17f))
        // (seen on every button, black on black too)
        if (colors != null) drawCircle(c.copy(alpha = c.alpha * 0.45f), 8.9f, Offset(12f, 12f), style = Stroke(1f))
    }

    private fun canvas(fill: ((Size, Color) -> Brush)? = null, draw: DrawScope.(Color) -> Unit) = ChoiceIcon(fill) { c -> Canvas(Modifier.size(24.dp)) { val k = size.width / 24f; withTransform({ scale(k, k, Offset.Zero) }) { draw(c) } } }

    private fun draw(name: String): ChoiceIcon {
        if (name.startsWith("!")) return pie(color(name.drop(1)))
        fun faint(c: Color) = c.copy(alpha = c.alpha * 0.12f)
        return when (name) {
            "own colors" -> icon(Icons.Filled.Palette)
            "none" -> icon(Icons.Filled.Block)
            "what is there" -> icon(Icons.Filled.Image)
            "keyed area" -> icon(Icons.Filled.Colorize)
            "a chosen element" -> icon(Icons.Filled.TouchApp)
            "brightness" -> icon(Icons.Filled.Brightness6)
            "gradient around" -> box { s, c -> Brush.sweepGradient(listOf(c, faint(c), c), middle(s)) }
            "gradient down" -> box { _, c -> Brush.verticalGradient(listOf(c, faint(c))) }
            "gradient across" -> box { _, c -> Brush.horizontalGradient(listOf(c, faint(c))) }
            "gradient diagonal" -> box { _, c -> Brush.linearGradient(listOf(c, faint(c))) }
            "gradient from center" -> box { s, c -> Brush.radialGradient(listOf(c, faint(c)), middle(s), s.maxDimension / 2) }
            "rainbow around" -> box { s, _ -> Brush.sweepGradient(HUES, middle(s)) }
            "rainbow across" -> box { _, _ -> Brush.horizontalGradient(HUES) }
            "one color" -> pie(null)
            "two colors" -> pie(null, { if (it == 0) 1f else 0.35f }, 2)
            "three in turn" -> pie(null, { 1f - 0.36f * it }, 3)
            else -> {
                val parts = PARTS.getOrPut(name) { DRAWN.getValue(name).split('|').map { it[0] to PathParser().parsePathString(it.drop(1)).toPath() } }
                canvas { c -> for ((how, path) in parts) part(how, path, c) }
            }
        }
    }
    private val PARTS = HashMap<String, List<Pair<Char, Path>>>()

    /** s = a line, t = a thick one, d = a faint one; f = filled, h = half, g = faint. */
    private fun DrawScope.part(how: Char, path: Path, c: Color) {
        fun line(w: Float, a: Float) = drawPath(path, c.copy(alpha = c.alpha * a), style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
        when (how) { 's' -> line(1.7f, 1f); 't' -> line(3f, 1f); 'd' -> line(1.3f, 0.45f); 'f' -> drawPath(path, c); 'h' -> drawPath(path, c.copy(alpha = c.alpha * 0.6f)); else -> drawPath(path, c.copy(alpha = c.alpha * 0.28f)) }
    }

    // ---- drawings, 24 x 24

    private fun dot(x: Number, y: Number, r: Number) = "M${x.toFloat() - r.toFloat()} ${y}a$r $r 0 1 0 ${2 * r.toFloat()} 0a$r $r 0 1 0 ${-2 * r.toFloat()} 0Z"
    private fun bar(x: Number, y: Number, w: Number, h: Number) = "M$x ${y}h${w}v${h}h${-w.toFloat()}Z"
    private val SIX = "M12 3L19.8 7.5V16.5L12 21L4.2 16.5V7.5Z"
    private const val FR = "dM4 4H20V20H4Z"
    private val T = "f" + bar(3, 2.5, 18, 4.5); private val B = "f" + bar(3, 17, 18, 4.5); private val L = "f" + bar(2.5, 3, 4.5, 18); private val R = "f" + bar(17, 3, 4.5, 18)
    private const val TL = "tM4 11V4H11"; private const val TR = "tM13 4H20V11"; private const val BR = "tM20 13V20H13"; private const val BL = "tM11 20H4V13"

    private val DRAWN: Map<String, String> = mapOf(
        // how it plays, wanders and burns; beams and pools of light
        "straight on" to "sM3 20L20 4M12.5 4H20V11.5", "backward in time" to "sM21 20L4 4M11.5 4H4V11.5", "rests at the end" to "sM2 19L13 6H22", "in surges" to "sM2 20Q7 19 7 14T12 9T17 4H22",
        "jumps about" to "f${dot(4, 18, 2.2)}${dot(20, 6, 2.2)}${dot(18, 19, 2.2)}|sM5 14Q8 3 17 5|dM20 9Q23 14 20 16",
        "steady" to "f${dot(12, 12, 4)}|sM12 2V5M12 19V22M2 12H5M19 12H22M5 5L7 7M17 17L19 19M19 5L17 7M7 17L5 19", "flickers" to "sM2 13L5 6L7 17L10 9L12 20L15 4L18 15L20 9L22 13",
        "blinks" to "sM2 18H6V6H11V18H16V6H21V18", "strobes" to "fM13 2L4 14H11L9.5 22L19 9.5H12.5Z", "fails now and then" to "sM2 7H8V18H10V7H11.5V18H15V7H22",
        "blurred copy" to "g${dot(12, 12, 10)}|g${dot(12, 12, 7.6)}|f${dot(12, 12, 4.4)}", "dark copy" to "f${bar(3, 3, 13, 13)}|gM18 8H21V21H8V18H18Z", "the still picture" to "sM3 4H21V20H3ZM3 17L9 11L13 15L16 12L21 17|f${dot(15.5, 8, 1.6)}",
        "beam as it is" to "hM9 3H15L21 21H3Z", "soft beam" to "gM9 3H15L22 21H2Z|gM10 3H14L18 21H6Z|hM11 3H13L15 21H9Z", "hard beam" to "fM9 3H15L21 21H3Z",
        "striped beam" to "fM9 3H10.4L6.4 21H3ZM11.3 3H12.7L13.8 21H10.2ZM13.6 3H15L21 21H17.6Z", "shimmering beam" to "gM9 3H15L21 21H3Z|sM10 5L5.5 19M12 4V20M14 5L17 15",
        "one ring" to "tM12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4", "window" to "f${bar(3.5, 3.5, 7.6, 7.6)}${bar(12.9, 3.5, 7.6, 7.6)}${bar(3.5, 12.9, 7.6, 7.6)}${bar(12.9, 12.9, 7.6, 7.6)}",
        "struck in the middle" to "sM12 12L12 2M12 12L21 8M12 12L18 21M12 12L6 21M12 12L3 8M9 8.6L15 8.8L15.6 14.4L9.4 15.4L8 11Z",
        "upright bar" to "g${bar(3, 3, 18, 18)}|f${bar(9, 3, 6, 18)}", "level bar" to "g${bar(3, 3, 18, 18)}|f${bar(3, 9, 18, 6)}",
        // where: a frame with that part of it strong
        "side all" to "tM4 4H20V20H4Z", "side top" to "$FR|$T", "side bottom" to "$FR|$B", "side left" to "$FR|$L", "side right" to "$FR|$R", "side top and bottom" to "$FR|$T|$B", "side left and right" to "$FR|$L|$R",
        "side corners" to "$FR|$TL|$TR|$BL|$BR", "side top left" to "$FR|$TL", "side top right" to "$FR|$TR", "side bottom left" to "$FR|$BL", "side bottom right" to "$FR|$BR",
        "side diagonal ↘" to "$FR|$TL|$BR", "side diagonal ↙" to "$FR|$TR|$BL", "side middle" to "$FR|f${dot(12, 12, 3.6)}", "whole frame" to "f${bar(4, 4, 16, 16)}", "the element" to "$FR|f${dot(12, 12, 5.2)}",
        "side top middle" to "$FR|f${bar(8.5, 2.5, 7, 4.5)}", "side all without corners" to FR,
        // ways to go
        "go up" to "sM12 21V4M5 11L12 4L19 11", "go down" to "sM12 3V20M5 13L12 20L19 13", "go left" to "sM21 12H4M11 5L4 12L11 19", "go right" to "sM3 12H20M13 5L20 12L13 19",
        "free" to "sM12 3A9 9 0 1 0 12 21A9 9 0 1 0 12 3M12 12L16.6 7.4|f${dot(12, 12, 1.8)}", "sideways" to "sM2 12H22M7 7L2 12L7 17M17 7L22 12L17 17", "up and down" to "sM12 2V22M7 7L12 2L17 7M7 17L12 22L17 17",
        "every way" to "sM12 2V22M2 12H22M9 5L12 2L15 5M9 19L12 22L15 19M5 9L2 12L5 15M19 9L22 12L19 15", "back and forth" to "sM3 8H20M16 4L20 8L16 12M21 16H4M8 12L4 16L8 20",
        "clockwise" to "sM19.8 14.5A8.5 8.5 0 1 1 18.4 6.4M18.9 2V6.9H14", "counterclockwise" to "sM4.2 14.5A8.5 8.5 0 1 0 5.6 6.4M5.1 2V6.9H10",
        "outward" to "sM14 10L21 3M16 3H21V8M10 14L3 21M3 16V21H8M10 10L3 3M3 8V3H8M14 14L21 21M21 16V21H16", "inward" to "sM21 3L14 10M14 5V10H19M3 21L10 14M5 14H10V19M3 3L10 10M10 5V10H5M21 21L14 14M19 14H14V19",
        "zoom in" to "sM10 4A6 6 0 1 0 10 16A6 6 0 1 0 10 4M14.5 14.5L21 21M7 10H13M10 7V13", "zoom out" to "sM10 4A6 6 0 1 0 10 16A6 6 0 1 0 10 4M14.5 14.5L21 21M7 10H13",
        "the way it came" to "sM9 4L4 9L9 14M4 9H14A5.5 5.5 0 0 1 14 20H8", "onward" to "sM3 12H16M10 6L16 12L10 18M20.5 5V19",
        "diagonal line" to "sM4 20L20 4", "other diagonal" to "sM4 4L20 20", "drift slanted" to "sM4 4L19 19M19 9V19H9", "in an arc" to "sM3 18Q9 2 19 13M19.5 6.5V13.5H12.5",
        // what comes first: strong, half, faint
        "left to right" to "f${bar(3, 4, 5, 16)}|h${bar(9.5, 4, 5, 16)}|g${bar(16, 4, 5, 16)}", "right to left" to "g${bar(3, 4, 5, 16)}|h${bar(9.5, 4, 5, 16)}|f${bar(16, 4, 5, 16)}",
        "top to bottom" to "f${bar(4, 3, 16, 5)}|h${bar(4, 9.5, 16, 5)}|g${bar(4, 16, 16, 5)}", "bottom to top" to "g${bar(4, 3, 16, 5)}|h${bar(4, 9.5, 16, 5)}|f${bar(4, 16, 16, 5)}",
        "from the middle" to "g${dot(12, 12, 10)}|h${dot(12, 12, 6.6)}|f${dot(12, 12, 3.4)}", "from the outside" to "tM12 3.5A8.5 8.5 0 1 0 12 20.5A8.5 8.5 0 1 0 12 3.5|h${dot(12, 12, 5.6)}|g${dot(12, 12, 3)}",
        "from the middle row" to "g${bar(3, 4, 4, 16)}|f${bar(10, 4, 4, 16)}|g${bar(17, 4, 4, 16)}",
        "diagonally" to "fM3 3H12L3 12Z|hM14 3H21V5L5 21H3V14Z|gM21 8V21H8Z", "random" to "sM6 3H18A3 3 0 0 1 21 6V18A3 3 0 0 1 18 21H6A3 3 0 0 1 3 18V6A3 3 0 0 1 6 3Z|f${dot(8, 8, 1.7)}${dot(16, 8, 1.7)}${dot(12, 12, 1.7)}${dot(8, 16, 1.7)}${dot(16, 16, 1.7)}",
        "all together" to "f${bar(3.5, 3.5, 7.5, 7.5)}${bar(13, 3.5, 7.5, 7.5)}${bar(3.5, 13, 7.5, 7.5)}${bar(13, 13, 7.5, 7.5)}", "one after another" to "f${dot(4.5, 12, 3.3)}|h${dot(12, 12, 3.3)}|g${dot(19.5, 12, 3.3)}",
        "every other one" to "f${dot(4, 12, 2.3)}${dot(14.7, 12, 2.3)}|g${dot(9.3, 12, 2.3)}${dot(20, 12, 2.3)}", "every other row" to "f${bar(4, 3, 16, 3.4)}${bar(4, 13, 16, 3.4)}|g${bar(4, 8, 16, 3.4)}${bar(4, 18, 16, 3.4)}",
        "front to back" to "gM9 9V3H21V15H15V9Z|f${bar(3, 9, 12, 12)}", "back to front" to "g${bar(3, 9, 12, 12)}|fM9 7V3H21V15H17V7Z",
        // motions
        "still" to "f${bar(6, 5, 4, 14)}${bar(14, 5, 4, 14)}", "march" to "sM2 7H6M10 7H14M18 7H22M3 16H19M15 12L19 16L15 20", "pulse" to "f${dot(12, 12, 3.6)}|dM12 5A7 7 0 1 0 12 19A7 7 0 1 0 12 5|dM12 1.8A10.2 10.2 0 1 0 12 22.2A10.2 10.2 0 1 0 12 1.8",
        "twinkle" to "fM10 3Q11 11 19 12Q11 13 10 21Q9 13 1 12Q9 11 10 3Z|fM19 2Q19.4 5.6 23 6Q19.4 6.4 19 10Q18.6 6.4 15 6Q18.6 5.6 19 2Z", "chase" to "g${dot(3.5, 12, 1.8)}|h${dot(10, 12, 2.4)}|f${dot(18.5, 12, 3.6)}",
        "shine" to "$FR|fM9 4H14L10 20H5Z", "sway" to "sM12 3L17 15|f${dot(17.8, 17, 3)}|dM5 17Q12 23 21 15", "wiggle" to "sM2 12Q4.5 4 7 12T12 12T17 12T22 12", "bounce" to "sM2 20Q5 -2 10 20Q13 6 17 20Q19 14 22 20",
        "in circles" to "sM12 4A8 8 0 1 0 20 12M16.5 14.5L20 11L23 14.8|f${dot(12, 4, 2.4)}", "figure eight" to "sM12 12C9 6.5 2.5 7 2.5 12S9 17.5 12 12S21.5 7 21.5 12S15 17.5 12 12Z", "heartbeat" to "sM1.5 13H7L9 8L12.5 20L15.5 4L17.5 13H22.5",
        "swap places" to "sM3 8H20M16 4L20 8L16 12M21 16H4M8 12L4 16L8 20", "pop in and out" to "f${dot(12, 12, 2.4)}|sM12 2V5.5M12 18.5V22M2 12H5.5M18.5 12H22M5 5L7.4 7.4M16.6 16.6L19 19M19 5L16.6 7.4M7.4 16.6L5 19",
        "spin both ways" to "sM4 10A8.3 8.3 0 0 1 19 7M19.6 2.6V7.4H14.8M20 14A8.3 8.3 0 0 1 5 17M4.4 21.4V16.6H9.2", "face the motion" to "fM21 12L5 4L9 12L5 20Z", "big and small in turn" to "f${dot(4, 12, 1.6)}${dot(11.5, 12, 4.2)}${dot(19, 12, 1.6)}",
        // looks of a line or a face
        "solid" to "tM2 12H22", "dashed" to "tM2.5 12H6M10.5 12H13.5M18 12H21.5", "dotted" to "f${dot(3, 12, 1.8)}${dot(9, 12, 1.8)}${dot(15, 12, 1.8)}${dot(21, 12, 1.8)}", "wavy" to "sM1.5 12Q4.2 5 7 12T12.4 12T17.8 12T23 12",
        "zigzag" to "sM2 16L6 8L10 16L14 8L18 16L22 8", "double line" to "sM2 9H22M2 15H22", "sketchy" to "sM2 13Q8 9 13 12T22 10M3 15Q10 12 21 14", "scallops" to "sM2 16A3.4 3.4 0 0 1 8.7 16A3.4 3.4 0 0 1 15.4 16A3.4 3.4 0 0 1 22 16", "steps" to "sM2 18H8V12H14V6H22", "sawtooth" to "sM2 17L9 7V17L16 7V17L22 8",
        "sharp crests" to "sM2 16Q6 16 7 7Q8 16 12 16T17 7Q18 16 22 16",
        "filled" to "f${dot(12, 12, 8)}", "outline" to "sM12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4", "filled with an outline" to "sM12 2.8A9.2 9.2 0 1 0 12 21.2A9.2 9.2 0 1 0 12 2.8|f${dot(12, 12, 5.6)}",
        "corner round" to "sM4 21V13A9 9 0 0 1 13 4H21", "corner square" to "sM4 21V4H21", "corner cut" to "sM4 21V11L11 4H21",
        "smiling" to face("M7.5 14Q12 18.5 16.5 14", true), "asleep" to face("M10 16H14|sM7 10.5Q8.5 12 10 10.5M14 10.5Q15.5 12 17 10.5", false), "surprised" to face("M12 14A1.8 2.2 0 1 0 12 18.4A1.8 2.2 0 1 0 12 14", true), "laughing" to face("M7 9.8L8.7 8.4L10.4 9.8M13.6 9.8L15.3 8.4L17 9.8|fM7 13H17Q16 18.6 12 18.6T7 13Z", false),
        // patterns
        "stripes" to "fM3 3H7L3 7ZM12 3H17L3 17V12ZM21 4V9L9 21H4ZM21 14V19L19 21H14Z", "lines" to "sM3 5H21M3 9.7H21M3 14.3H21M3 19H21", "columns" to "f${bar(3.5, 3, 4, 18)}${bar(10, 3, 4, 18)}${bar(16.5, 3, 4, 18)}", "rows" to "f${bar(3, 3.5, 18, 4)}${bar(3, 10, 18, 4)}${bar(3, 16.5, 18, 4)}",
        "dots" to "f" + listOf(5, 12, 19).joinToString("") { y -> listOf(5, 12, 19).joinToString("") { x -> dot(x, y, 2) } }, "spots" to "f${dot(7, 7, 3.6)}${dot(17, 6, 2.2)}${dot(16.5, 15.5, 4)}${dot(6.5, 17.5, 2.6)}",
        "checks" to "f${bar(3, 3, 6, 6)}${bar(15, 3, 6, 6)}${bar(9, 9, 6, 6)}${bar(3, 15, 6, 6)}${bar(15, 15, 6, 6)}", "see-through" to "g${bar(3, 3, 6, 6)}${bar(15, 3, 6, 6)}${bar(9, 9, 6, 6)}${bar(3, 15, 6, 6)}${bar(15, 15, 6, 6)}|$FR",
        "waves" to "sM2 7Q4.5 3 7 7T12 7T17 7T22 7M2 13Q4.5 9 7 13T12 13T17 13T22 13M2 19Q4.5 15 7 19T12 19T17 19T22 19", "rings" to "sM12 2.5A9.5 9.5 0 1 0 12 21.5A9.5 9.5 0 1 0 12 2.5M12 7.2A4.8 4.8 0 1 0 12 16.8A4.8 4.8 0 1 0 12 7.2|f${dot(12, 12, 1.6)}",
        "rays" to "sM12 2V7M12 17V22M2 12H7M17 12H22M4.9 4.9L8.5 8.5M15.5 15.5L19.1 19.1M19.1 4.9L15.5 8.5M8.5 15.5L4.9 19.1", "grid" to "sM3 3H21V21H3ZM9 3V21M15 3V21M3 9H21M3 15H21", "offset rows" to "sM3 4H21V20H3ZM3 9.3H21M3 14.6H21M9 4V9.3M16 4V9.3M12.5 9.3V14.6M9 14.6V20M16 14.6V20",
        "offset columns" to "sM4 3H20V21H4ZM9.3 3V21M14.6 3V21M4 9H9.3M4 16H9.3M9.3 12.5H14.6M14.6 9H20M14.6 16H20", "honeycomb" to "s$SIX", "spiral" to "sM12 12.5C12 11 14.5 11 14.5 13C14.5 16 9 16 9 12C9 7 18 7 18 13C18 20.5 5 20 5 12C5 6 9.5 3 14 3", "crossed lines" to "sM3 21L21 3M3 12L12 3M12 21L21 12M3 3L21 21M12 3L21 12M3 12L12 21",
        "diagonal lines" to "sM3 12L12 3M3 21L21 3M12 21L21 12", "noise" to "f${dot(4, 5, 1)}${dot(9, 3.5, 1.3)}${dot(14, 6, 0.9)}${dot(20, 4, 1.2)}${dot(6, 10, 1.3)}${dot(11.5, 11, 1)}${dot(17, 10.5, 1.4)}${dot(21, 13, 0.9)}${dot(3.5, 15.5, 1)}${dot(8.5, 16, 1.3)}${dot(14, 15.5, 1.2)}${dot(5, 20.5, 1.2)}${dot(11, 20.5, 1)}${dot(18, 19, 1.3)}",
        "cells" to "sM3 4L9 7L8 13L3 15M9 7L15 4L15 2M15 4L20 8L22 7M20 8L18 14L12 16L8 13M18 14L22 17M12 16L11 22M3 15L5 21", "plain" to "sM4 4H20V20H4Z", "scattered" to "f${dot(5, 6, 2.2)}${dot(13, 4, 1.5)}${dot(19.5, 9, 2.4)}${dot(9.5, 12.5, 1.7)}${dot(16, 16, 2)}${dot(4.5, 18.5, 1.6)}${dot(11.5, 20, 2.2)}",
        "on a ring" to "f" + (0 until 8).joinToString("") { val a = it * 0.7854; dot("%.2f".format(java.util.Locale.ROOT, 12 + 8.6 * Math.cos(a)).toFloat(), "%.2f".format(java.util.Locale.ROOT, 12 + 8.6 * Math.sin(a)).toFloat(), 1.9) },
        "triangles" to "fM12 3L17 11.5H7ZM7 12.5L12 21H2ZM17 12.5L22 21H12Z", "fan" to "sM12 21L2.5 9M12 21L7 5M12 21V3.5M12 21L17 5M12 21L21.5 9", "twill" to "sM3 9L9 3M3 15L15 3M3 21L21 3M9 21L21 9M15 21L21 15", "wave" to "sM1.5 12Q6.5 -1 12 12T22.5 12",
        "sunflower" to "f" + (0 until 14).joinToString("") { val a = it * 2.39996; val r = 2.6 * Math.sqrt(it.toDouble()); dot("%.2f".format(java.util.Locale.ROOT, 12 + r * Math.cos(a)).toFloat(), "%.2f".format(java.util.Locale.ROOT, 12 + r * Math.sin(a)).toFloat(), 1.4) },
        "crosses" to "sM7 3V11M3 7H11M17 13V21M13 17H21M17 4V10M14 7H20M7 14V20M4 17H10", "line art" to "sM3 12H21", "oval" to "fM12 5.5A9.5 6.5 0 1 0 12 18.5A9.5 6.5 0 1 0 12 5.5Z", "box" to "f${bar(3, 5.5, 18, 13)}", "rounded" to "fM7 5.5H17A4 4 0 0 1 21 9.5V14.5A4 4 0 0 1 17 18.5H7A4 4 0 0 1 3 14.5V9.5A4 4 0 0 1 7 5.5Z",
        "iris" to "sM12 3A9 9 0 1 0 12 21A9 9 0 1 0 12 3M12 3L17 12M20 8L14.5 16.5M20 16L10 17M12 21L7 12M4 16L9.5 7.5M4 8L14 7",
        // wipes
        "shapes open" to "$FR|f${dot(12, 12, 5)}", "gaps close" to "fM3 3H21V21H3ZM12 17A5 5 0 1 0 12 7A5 5 0 1 0 12 17Z", "shapes open, then gaps open" to "$FR|f${dot(8, 12, 3.6)}|sM17 8.4A3.6 3.6 0 1 0 17 15.6A3.6 3.6 0 1 0 17 8.4", "in and out from the inside" to "sM12 3A9 9 0 1 0 12 21A9 9 0 1 0 12 3M12 7V17M9 10L12 7L15 10M9 14L12 17L15 14",
        // past the edge
        "mirrored" to "f M10 5V19L2 19Z".replace("f ", "f") + "|gM14 5V19L22 19Z|dM12 2V22", "repeated" to "f${bar(2, 9, 6, 6)}|h${bar(9.2, 9, 6, 6)}|g${bar(16.4, 9, 6, 6)}", "edge stretched" to "f${bar(3, 4, 7, 16)}|sM12 6H21M12 12H21M12 18H21",
        "outside" to "gM4 4H20V20H4Z|sM2 2H22V22H2Z", "on the edge" to "gM4 4H20V20H4Z|sM4 4H20V20H4Z", "inside" to "gM3 3H21V21H3Z|sM7 7H17V17H7Z",
        "the frame" to "tM4 4H20V20H4Z|g${dot(12, 12, 5)}", "the element's outline" to "$FR|sM12 5.5L13.9 9.6L18.4 10.1L15 13.1L16 17.5L12 15.2L8 17.5L9 13.1L5.6 10.1L10.1 9.6Z",
        "arch" to "fM4 21V11A8 8 0 0 1 20 11V21Z", "tall" to "f${bar(8, 2.5, 8, 19)}", "wide" to "f${bar(2.5, 8, 19, 8)}", "blinds" to "f${bar(3, 3, 18, 2.6)}${bar(3, 8, 18, 2.6)}${bar(3, 13, 18, 2.6)}${bar(3, 18, 18, 2.6)}", "bands" to "f${bar(3, 3, 18, 4.5)}|h${bar(3, 9.7, 18, 4.5)}|g${bar(3, 16.5, 18, 4.5)}",
        "toward you" to "f${dot(12, 12, 7)}|sM12 1V2.5M12 21.5V23M1 12H2.5M21.5 12H23", "away" to "f${dot(12, 12, 2.2)}|dM12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4",
        // which elements
        "only this element" to "f${bar(3.5, 3.5, 7.5, 7.5)}|g${bar(13, 3.5, 7.5, 7.5)}${bar(3.5, 13, 7.5, 7.5)}${bar(13, 13, 7.5, 7.5)}", "only the others" to "g${bar(3.5, 3.5, 7.5, 7.5)}|f${bar(13, 3.5, 7.5, 7.5)}${bar(3.5, 13, 7.5, 7.5)}${bar(13, 13, 7.5, 7.5)}",
        "in front" to "gM9 9V3H21V15H15V9Z|f${bar(3, 9, 12, 12)}", "behind the element" to "g${bar(3, 9, 12, 12)}|fM9 7V3H21V15H17V7Z",
        "bounce back" to "sM3 5L17 12L3 19M7 18.9L3 19L4.6 15.2M20.5 3V21", "run out" to "sM2 12H21M16 7L21 12L16 17|dM12 3V8M12 16V21", "two points" to "f${dot(6, 12, 3.4)}${dot(18, 12, 3.4)}", "drops anywhere" to "fM7 3Q11.5 9 7 11.5Q2.5 9 7 3ZM17 6Q21 11.5 17 14Q13 11.5 17 6ZM9.5 13.5Q13 18.5 9.5 21Q6 18.5 9.5 13.5Z",
        "bright parts" to "sM12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4|fM12 4A8 8 0 0 1 12 20Z", "dark parts" to "sM12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4|fM12 4A8 8 0 0 0 12 20Z",
        "along the edge" to "$FR|fM16.5 9L20 15L23.4 9Z", "upright" to "sM12 3V21M8 7L12 3L16 7",
    )

    private fun face(mouth: String, eyes: Boolean) = "sM12 3A9 9 0 1 0 12 21A9 9 0 1 0 12 3$mouth" + if (eyes) "|f${dot(8.7, 9.8, 1.4)}${dot(15.3, 9.8, 1.4)}" else ""

    /** Other words for the same. */
    private val SAME: Map<String, String> = buildMap {
        fun like(name: String, vararg words: String) { for (w in words) put(w, name) }
        like("steps", "in steps"); like("still", "stays in place"); like("in circles", "in a circle"); like("sideways", "side to side"); like("pulse", "pulses")
        like("rainbow around", "through the rainbow"); like("two colors", "to a second color"); like("three in turn", "in color steps"); like("cells", "shards"); like("grid", "square panes"); like("none", "nothing")
        like("side all", "all", "all edges", "all four", "all around", "around its box")
        like("side corners", "corners only", "corners"); like("side left and right", "both sides", "sides", "from the sides", "on both sides")
        like("side top", "above", "from above"); like("side bottom", "below", "from below"); like("side middle", "middle", "the middle", "in the middle", "center", "the center", "centered")
        like("go up", "up", "rising", "upward", "upwards", "rise", "rises", "rise up"); like("go down", "down", "falling", "downward", "fall", "drop", "sinking")
        like("go left", "to the left", "leftward", "leading", "backward"); like("go right", "to the right", "rightward", "trailing", "forward", "one way", "in one direction")
        like("free", "my own angle", "own angle"); like("sideways", "horizontal", "side to side", "level", "lying", "drift sideways"); like("up and down", "vertical", "upright", "up / down", "over and under", "top over bottom")
        like("every way", "all ways", "every direction"); like("back and forth", "both ways", "there and back", "alternate", "in and out"); like("zoom in", "in"); like("zoom out", "out")
        like("outward", "out from center", "bursts apart"); like("the way it came", "going back"); like("onward", "moving on")
        like("left to right", "column by column"); like("right to left"); like("top to bottom", "row by row"); like("bottom to top", "from the bottom up")
        like("from the middle", "center out", "from the center", "from the middle out", "out from the middle", "from the inside", "from the point outward"); like("from the outside", "from the rim inward", "from the edges", "outside in")
        like("random", "mixed", "at random", "any order", "all kinds", "any of three", "shuffled"); like("all together", "all at once", "together", "all elements")
        like("one after another", "one by one", "in turn"); like("every other one", "every other"); like("diagonally", "diagonal", "wave across")
        like("still", "stands still", "steady"); like("pulse", "pulses", "pulsing", "swells"); like("twinkle", "twinkling", "glint"); like("chase", "running", "running wave"); like("march", "marching ants")
        like("sway", "sways", "swing", "swings", "pendulum"); like("wiggle", "wobble", "shake"); like("bounce", "bounces", "hop", "hops"); like("in circles", "go in circles", "in a circle", "something circling")
        like("clockwise", "spin", "spins", "turns", "turned"); like("figure eight", "figure 8")
        like("double line", "double"); like("filled", "filled shape behind"); like("outline", "outline only")
        like("checks", "checker", "checkered", "checkerboard"); like("offset rows", "bricks", "brick"); like("grid", "square grid"); like("honeycomb", "hexagons", "hexagon", "six-sided"); like("rays", "spokes")
        like("noise", "grain", "static", "tv static"); like("waves", "ripples"); like("spiral", "spirals"); like("on a ring", "ring"); like("wave", "smooth", "in a wave", "color wave"); like("dots", "round dots")
        like("whole frame", "the whole frame", "everything", "all over", "everywhere", "full frame"); like("the element", "element", "on element", "element shape", "this element")
        like("box", "rectangle"); like("away", "away from you"); like("whole frame", "the whole picture"); like("side left", "left only", "left half"); like("side right", "right only", "right half"); like("side top", "top only", "top half"); like("side bottom", "bottom only", "bottom half"); like("side top left", "top left quarter")
        like("none", "nothing", "nowhere"); like("one color", "in one color"); like("two colors", "two in turn", "my two colors", "two own colors", "first to second"); like("rainbow around", "rainbow", "whole rainbow", "any hue")
        like("own colors", "its own", "by the picture", "own"); like("what is there", "what is behind it", "as it is", "as they are"); like("gradient down", "gradient", "linear"); like("gradient from center", "glow from the middle", "radial"); like("gradient around", "angle")
        like("dotted", "dot"); like("dashed", "dashes"); like("diagonal line", "slanted"); like("solid", "straight"); like("mirrored", "mirror", "reflected"); like("repeated", "repeat")
    }
}
