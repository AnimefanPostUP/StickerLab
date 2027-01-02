package com.subspace.stickerlab.ui.editor

import com.subspace.stickerlab.ui.common.toggleMark
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Interests
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.subspace.stickerlab.anim.CopyFormations
import com.subspace.stickerlab.anim.PatternShapes
import com.subspace.stickerlab.anim.TrailTextures
import com.subspace.stickerlab.data.ParamKind
import com.subspace.stickerlab.data.ParamPick
import com.subspace.stickerlab.data.ParamSpec
import com.subspace.stickerlab.data.ParticleSpecs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** What stands on the button of an option: a drawing, 24 x 24, in the button's color. */
internal class ChoiceIcon(
    /** Set for colors and gradients: what fills the whole button instead of standing on it, for its size and the color of what is drawn. */
    val fill: ((Size, Color) -> androidx.compose.ui.graphics.Brush)? = null,
    val draw: @Composable (Color) -> Unit,
)

/** Pictures for a choice's options that show what is set there right now (a gradient's in its own colors), instead of [ChoiceIcons]'. */
internal val LocalChoicePictures = androidx.compose.runtime.compositionLocalOf<((ParamSpec) -> List<ChoiceIcon?>?)?> { null }

/** The choices of a Gradient effect [m] in its own colors: its shape as it is turned, and what comes beyond its ends. */
internal fun gradientPictures(m: com.subspace.stickerlab.data.Effect): (ParamSpec) -> List<ChoiceIcon?>? {
    val stops = com.subspace.stickerlab.data.Gradients.sorted(m)
    fun cols(at: (Float) -> Float, back: Boolean = false) = (if (back) stops.asReversed() else stops).map { at(it.pos) to androidx.compose.ui.graphics.Color(it.color) }.toTypedArray()
    val turn = m.p("angle") * (Math.PI / 180).toFloat()
    fun line(s: Size, by: Float, vararg c: Pair<Float, Color>, tile: androidx.compose.ui.graphics.TileMode = androidx.compose.ui.graphics.TileMode.Clamp): androidx.compose.ui.graphics.Brush {
        val d = Offset(kotlin.math.cos(turn) * s.width, kotlin.math.sin(turn) * s.height) * (0.5f * by); val at = Offset(s.width / 2, s.height / 2)
        return androidx.compose.ui.graphics.Brush.linearGradient(*c, start = at - d, end = at + d, tileMode = tile)
    }
    fun pic(f: (Size) -> androidx.compose.ui.graphics.Brush) = ChoiceIcon({ s, _ -> f(s) }) { }
    return { p ->
        when (p.key) {
            "kind" -> listOf(
                pic { s -> line(s, 1f, *cols({ it })) },
                pic { s -> androidx.compose.ui.graphics.Brush.radialGradient(*cols({ it }), center = Offset(s.width / 2, s.height / 2), radius = s.maxDimension / 2) },
                pic { s -> androidx.compose.ui.graphics.Brush.sweepGradient(*cols({ it }), center = Offset(s.width / 2, s.height / 2)) },
                pic { s -> line(s, 1f, *cols({ 0.5f - it / 2 }, back = true), *cols({ 0.5f + it / 2 })) },
            )
            "tile" -> listOf(androidx.compose.ui.graphics.TileMode.Clamp, androidx.compose.ui.graphics.TileMode.Repeated, androidx.compose.ui.graphics.TileMode.Mirror).map { t -> pic { s -> line(s, 0.34f, *cols({ it }), tile = t) } }
            else -> null
        }
    }
}

/** A button filled with [fill], with a ring in it while it is picked ([on]). */
@Composable
internal fun Modifier.filled(fill: (Size, Color) -> androidx.compose.ui.graphics.Brush, on: Boolean, round: Int = 8): Modifier {
    val c = MaterialTheme.colorScheme
    return drawBehind {
        drawRect(fill(size, c.onSurface))
        if (on) for ((w, ink) in listOf(4.5f to Color.Black, 2.5f to Color.White)) {
            val gap = 3.5.dp.toPx(); val r = (round - 2).dp.toPx().coerceAtLeast(0f)
            drawRoundRect(ink, Offset(gap, gap), Size(size.width - 2 * gap, size.height - 2 * gap), androidx.compose.ui.geometry.CornerRadius(r), style = Stroke(w.dp.toPx()))
        }
    }
}

/** The options that are shapes, grids, lines, formations or among [ChoiceWords] have icons instead of their names. */
internal object ChoiceIcons {
    /** An icon for each of [p]'s options, null for one that has none (it keeps its name); null = too few of them have one. */
    fun of(p: ParamSpec): List<ChoiceIcon?>? {
        if (p.kind != ParamKind.CHOICE || p.menu) return null
        lines(p)?.let { return it }
        val keys = p.options.map(::keyOf)
        // (two that would look the same: the second one keeps its name)
        val icons = keys.mapIndexed { i, k -> k?.takeIf { keys.indexOf(k) == i }?.let(::icon) ?: ChoiceWords.random.takeIf { p.options[i] in RANDOM } }
        return icons.takeIf { p.pick == ParamPick.SHAPE || p.options.size > 1 && it.all { i -> i != null } }
            ?: ChoiceWords.of(p.key, p.options) { keyOf(it)?.let(::icon) }
    }

    private const val NONE = "none"
    private val RANDOM = setOf("Mixed", "All kinds", "Random")
    private val SAME = mapOf(
        "round" to "circle", "dot" to "circle", "ball" to "circle", "box" to "square", "cross" to "plus", "crosses" to "plus", "hoop" to "ring", "raindrop" to "drop",
        "glint" to "sparkle", "four-point" to "sparkle", "4-point star" to "sparkle", "five-point star" to "star", "6-point star" to "six-point star", "nothing" to NONE,
        "lightning" to "lightning bolt", "bolt" to "lightning bolt", "note" to "music note", "petal" to "petal", "leave" to "leaf",
    )
    private val own by lazy { PatternShapes.names.withIndex().associate { (i, n) -> n.lowercase() to i } }
    private val particle by lazy { ParticleSpecs.SHAPES.withIndex().filter { it.index != ParticleSpecs.SHAPE_IMAGE }.associate { (i, n) -> n.lowercase() to i } }

    /** The shape an option is named after ("Hearts" = heart). */
    private fun keyOf(option: String): String? {
        val n = option.lowercase()
        return listOf(n, n.removeSuffix("s")).map { SAME[it] ?: it }.firstOrNull { it == NONE || it in own || it in particle }
    }

    private fun icon(key: String): ChoiceIcon = when {
        key == NONE -> ChoiceIcon { Icon(Icons.Filled.Block, null, Modifier.size(20.dp), tint = it) }
        key in own -> { val path = PatternShapes.path(own.getValue(key)).asComposePath(); drawn { c -> withTransform({ translate(12f, 12f); scale(9f, 9f, Offset.Zero) }) { drawPath(path, c) } } }
        else -> { val id = particle.getValue(key); ChoiceIcon { Image(shapeImage(id), null, Modifier.size(22.dp), colorFilter = ColorFilter.tint(it)) } }
    }

    private fun drawn(draw: DrawScope.(Color) -> Unit) = ChoiceIcon { c ->
        Canvas(Modifier.size(24.dp)) { val k = size.width / 24f; withTransform({ scale(k, k, Offset.Zero) }) { draw(c) } }
    }

    // ---- grids and lines

    private fun lines(p: ParamSpec): List<ChoiceIcon?>? = when {
        p.key == "grid" && "Honeycomb" in p.options && "Brick" in p.options -> p.options.map { GRIDS[it]?.let(::dots) }
        p.key == "connect" && "Circuit" in p.options -> p.options.map { JOINED[it]?.let(::stroked) }
        p.key == "form" && "Garland" in p.options -> p.options.map { FORMS[it]?.let(::stroked) }
        p.key == "lineStyle" && "Tapered" in p.options -> p.options.map(::look)
        p.label == "Formation" -> if ("Sunflower" in p.options) p.options.indices.map(::formation) else p.options.map { FLYING[it]?.let(::dots) }
        else -> null
    }

    /** Copy formation's [shape], drawn by the effect's own places; as many dots as make it clear. */
    private fun formation(shape: Int): ChoiceIcon {
        val at = CopyFormations.places(shape, FORMATION_DOTS[shape] ?: 9)
        fun middle(of: Int) = at.filterIndexed { i, _ -> i % 2 == of }.let { (it.min() + it.max()) / 2f }
        val mx = middle(0); val my = middle(1); var far = 0.01f
        for (i in at.indices step 2) far = maxOf(far, kotlin.math.abs(at[i] - mx), kotlin.math.abs(at[i + 1] - my))
        val r = if (at.size > 26) 1.35f else 1.7f
        return drawn { c -> for (i in at.indices step 2) drawCircle(c, r, Offset(12f + (at[i] - mx) / far * 9.8f, 12f + (at[i + 1] - my) / far * 9.8f)) }
    }
    // (by the number of the formation: honeycomb 1, two rings 3, rings in rings 4 …)
    private val FORMATION_DOTS = mapOf(1 to 9, 2 to 10, 3 to 15, 4 to 19, 5 to 16, 6 to 19, 7 to 16, 8 to 20, 9 to 12, 10 to 12, 11 to 12, 12 to 20, 13 to 16, 14 to 7, 15 to 8, 16 to 8, 17 to 12, 18 to 12, 19 to 5, 20 to 5, 21 to 5, 22 to 9, 23 to 10)

    private fun dots(at: List<Offset>) = drawn { c -> for (o in at) drawCircle(c, 1.9f, o) }
    private fun stroked(d: String): ChoiceIcon {
        val path = androidx.compose.ui.graphics.vector.PathParser().parsePathString(d).toPath()
        return drawn { c -> drawPath(path, c, style = Stroke(1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
    }

    private fun rows(vararg xs: List<Float>) = xs.flatMapIndexed { j, l -> l.map { Offset(it, 4f + 16f * j / (xs.size - 1)) } }
    private val GRIDS: Map<String, List<Offset>> = mapOf(
        "Square" to rows(listOf(4f, 12f, 20f), listOf(4f, 12f, 20f), listOf(4f, 12f, 20f)),
        "Brick" to rows(listOf(3f, 11f, 19f), listOf(7f, 15f, 23f - 1f), listOf(3f, 11f, 19f)),
        "Honeycomb" to rows(listOf(8f, 16f), listOf(4f, 12f, 20f), listOf(8f, 16f)),
        "Diamond" to rows(listOf(12f), listOf(7f, 17f), listOf(2.5f, 12f, 21.5f), listOf(7f, 17f), listOf(12f)),
        "Rings" to listOf(Offset(12f, 12f)) + List(8) { val a = it * 0.7854f; Offset(12f + 8.5f * cos(a), 12f + 8.5f * sin(a)) },
        "Spiral" to List(9) { val a = it * 1.05f; val r = 0.5f + 1.15f * it; Offset(12f + r * cos(a), 12f + r * sin(a)) },
        "Scattered" to listOf(Offset(4f, 6f), Offset(11f, 3.5f), Offset(19.5f, 7f), Offset(8f, 11.5f), Offset(15f, 13f), Offset(3.5f, 18f), Offset(12f, 20f), Offset(20.5f, 18.5f)),
    )
    /** The formations of what flies by, to the right. */
    private val FLYING: Map<String, List<Offset>> = mapOf(
        "V" to listOf(Offset(20f, 12f), Offset(14.5f, 8f), Offset(14.5f, 16f), Offset(9f, 4f), Offset(9f, 20f)),
        "Line" to List(4) { Offset(3f + 6f * it, 12f) }, "One behind the other" to List(4) { Offset(3f + 6f * it, 12f) }, "Side by side" to List(4) { Offset(12f, 3f + 6f * it) },
        "Slanted line" to List(4) { Offset(20f - 5.3f * it, 4f + 5.3f * it) }, "Scattered" to GRIDS.getValue("Scattered"),
    )
    private val JOINED = mapOf(
        "Rows" to "M3 5H21M3 12H21M3 19H21", "Columns" to "M5 3V21M12 3V21M19 3V21", "Rows and columns" to "M3 8H21M3 16H21M8 3V21M16 3V21",
        "Diagonals" to "M3 13L13 3M3 21L21 3M11 21L21 11", "Zigzag" to "M3 9L7.5 4L12 9L16.5 4L21 9M3 19L7.5 14L12 19L16.5 14L21 19", "Triangles" to "M3 20L12 4L21 20ZM7.5 12H16.5L12 20Z",
        "Honeycomb" to "M12 3L19.8 7.5V16.5L12 21L4.2 16.5V7.5ZM12 3V0.8M19.8 16.5L22 17.8M4.2 16.5L2 17.8", "Nearest ones" to "M3 17L8 8L15 11L21 4M8 8L4 3M15 11L17 19L8 21L3 17",
        "Any of them" to "M3 5L19 9M5 20L10 4M12 21L21 14M14 3L17 20", "One long path" to "M3 4H21V9.3H3V14.6H21V20H3", "To the middle" to "M12 12L3 3M12 12L21 3M12 12L3 21M12 12L21 21M12 12V2M12 12V22M12 12H2M12 12H22",
        "Circuit" to "M2 7H8L12 11H16M16 11A2 2 0 1 0 20 11A2 2 0 1 0 16 11M2 17H12L15 20H22M12 2V5L16 6H22",
    )
    private val FORMS = mapOf(
        "Straight" to "M3 12H21", "Curved" to "M3 17Q12 1 21 17", "Wavy" to "M2 12Q5 5 8.7 12T15.4 12T22 12", "Stepped" to "M3 18H9V12H15V6H21", "Garland" to "M2 6Q7 18 12 6Q17 18 22 6",
    )

    private fun look(option: String): ChoiceIcon? = when (option) {
        "Solid" -> drawn { c -> drawLine(c, Offset(2f, 12f), Offset(22f, 12f), 2.6f) }
        "Dashed" -> drawn { c -> drawLine(c, Offset(1f, 12f), Offset(23f, 12f), 2.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 3.5f))) }
        "Dotted" -> drawn { c -> for (i in 0..3) drawCircle(c, 1.8f, Offset(3f + 6f * i, 12f)) }
        "Glowing" -> drawn { c -> for ((w, a) in listOf(11f to 0.2f, 7f to 0.35f, 2.4f to 1f)) drawLine(c.copy(alpha = c.alpha * a), Offset(5.5f, 12f), Offset(18.5f, 12f), w, StrokeCap.Round) }
        "Tapered" -> drawn { c -> drawPath(Path().apply { moveTo(1f, 12f); quadraticTo(12f, 6f, 23f, 12f); quadraticTo(12f, 18f, 1f, 12f); close() }, c) }
        else -> null
    }
}

/** One button of a [ChoiceIconRow]. */
@Composable
internal fun ChoiceTile(name: String, on: Boolean, onClick: () -> Unit, icon: ChoiceIcon? = null, content: @Composable (Color) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.height(TILE).widthIn(min = TILE).clip(RoundedCornerShape(8.dp)).then(icon?.fill?.let { Modifier.filled(it, on) } ?: Modifier.background(if (on) scheme.primary else scheme.surfaceContainerHighest)).toggleMark(on)
            .clickable(onClick = onClick).semantics { selected = on; contentDescription = name },
        contentAlignment = Alignment.Center,
    ) { if (icon?.fill == null) content(if (on) scheme.onPrimary else scheme.onSurface) }
}

/** The choice [spec] by [icons] (an option without one by its name), and behind them what else can be picked. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChoiceIconRow(spec: ParamSpec, icons: List<ChoiceIcon?>, value: Float, onChange: (Float) -> Unit, onCommit: () -> Unit) {
    val at = Math.round(value)
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        spec.options.forEachIndexed { i, name ->
            // (one that is no longer offered is still there where it is set)
            if (i < spec.offered || i == at) ChoiceTile(name, i == at, { if (i != at) { onChange(i.toFloat()); onCommit() } }, icons[i]) { ink ->
                icons[i]?.draw?.invoke(ink) ?: Text(name, Modifier.padding(horizontal = 9.dp), fontSize = 12.sp, maxLines = 1, color = ink)
            }
        }
        PickTiles(spec, value, onChange, onCommit)
    }
}

/** The buttons of what a choice can also be picked from ([ParamSpec.pick]): the particle shapes, the trails, another element. */
@Composable
internal fun PickTiles(spec: ParamSpec, value: Float, onChange: (Float) -> Unit, onCommit: () -> Unit) {
    val pick = spec.pick ?: return
    // (before the first try: what ✕ goes back to)
    val from = remember { floatArrayOf(value) }
    val at = ParamPick.of(value)
    val element = spec.wide && at == ParamPick.ELEMENT
    val kinds = if (spec.wide) listOf(ParamPick.SHAPE to 0, ParamPick.TRAIL to ParamPick.TRAILS) else listOf(pick to 0)
    for ((kind, first) in kinds) {
        val cur = at?.takeIf { !element && (!spec.wide || (it >= ParamPick.TRAILS) == (kind == ParamPick.TRAIL)) }?.let { it - first }
        val trail = kind == ParamPick.TRAIL
        PickRow(
            spec.label, kind, cur, onOpen = { from[0] = value },
            onSet = { id -> onChange(if (id == null) from[0] else (ParamPick.BASE + first + id).toFloat()) }, onCommit = onCommit,
        ) { open ->
            ChoiceTile(if (trail) "Particle trails" else "Particle shapes", cur != null, open) { ink ->
                when {
                    cur != null && trail -> Image(remember(cur) { TrailTextures.bitmap(cur).asImageBitmap() }, null, Modifier.size(30.dp, 14.dp), contentScale = ContentScale.FillBounds, colorFilter = ColorFilter.tint(ink))
                    cur != null -> Image(shapeImage(cur), null, Modifier.size(22.dp), colorFilter = ColorFilter.tint(ink))
                    else -> Icon(if (trail) Icons.Filled.Gesture else Icons.Filled.Interests, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
    if (spec.wide) ChoiceTile("Another element's shape", element, { onChange(if (element) spec.default else ParamPick.ELEMENT_VALUE); onCommit() }) { ink ->
        Icon(Icons.Filled.Layers, null, Modifier.size(20.dp), tint = if (element) ink else MaterialTheme.colorScheme.primary)
    }
}

/** What is picked of [spec], in words beside its label: the icons have none. */
internal fun pickedName(spec: ParamSpec, value: Float): String {
    val at = ParamPick.of(value) ?: return spec.options.getOrElse(Math.round(value)) { "" }
    return when {
        at == ParamPick.ELEMENT -> "Another element"
        at >= ParamPick.TRAILS -> TrailTextures.names.getOrElse(at - ParamPick.TRAILS) { "" }
        spec.pick == ParamPick.TRAIL -> TrailTextures.names.getOrElse(at) { "" }
        else -> ParticleSpecs.SHAPES.getOrElse(at) { "" }
    }
}

private val TILE = 34.dp
