package com.subspace.stickerlab.data.variants

import com.subspace.stickerlab.anim.BgStyles
import com.subspace.stickerlab.data.BgPages
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.EffectType.LINE_PATTERN
import com.subspace.stickerlab.data.EffectType.SHAPE_PATTERN
import com.subspace.stickerlab.data.FxFamily
import com.subspace.stickerlab.data.FxPage
import com.subspace.stickerlab.data.FxVariant
import com.subspace.stickerlab.data.ParamPick
import com.subspace.stickerlab.data.ParticleSpecs
import com.subspace.stickerlab.data.family

/** The options of Shape pattern and Line pattern by number, as anim/ext/PatternMakerFx.kt lists them. */
private const val circle = 0; private const val heart = 1; private const val star = 2; private const val flower = 3; private const val square = 4; private const val triangle = 5
private const val diamond = 6; private const val hexagon = 7; private const val plus = 8; private const val moon = 9; private const val drop = 10; private const val ring = 11
private const val cloud = 12; private const val cat = 13; private const val bear = 14; private const val bunny = 15; private const val ghost = 16; private const val paw = 17; private const val sparkle = 18

private const val rowsGrid = 0; private const val brick = 1; private const val honey = 2; private const val quincunx = 3; private const val rings = 4; private const val spiral = 5; private const val scattered = 6

private const val still = 0; private const val drift = 1; private const val fall = 2; private const val rise = 3; private const val slant = 4; private const val sway = 5
private const val bounce = 6; private const val orbit = 7; private const val wave = 8; private const val swap = 9

/** Scaling. */
private const val pulse = 1; private const val pop = 2; private const val beat = 3; private const val swell = 4; private const val inTurn = 5
/** Rotation. */
private const val spin = 1; private const val swing = 2; private const val wiggle = 3; private const val bothWays = 4; private const val ahead = 5
/** Colors. */
private const val one = 0; private const val two = 1; private const val three = 2; private const val any = 3; private const val byRow = 4; private const val gradient = 5; private const val rainbow = 6; private const val run = 7; private const val twinkle = 8

/** The particles' shape called [name], as a picked one. */
private fun shape(name: String): Float = (ParamPick.BASE + ParticleSpecs.SHAPES.indexOf(name).also { require(it >= 0) { "no particle shape $name" } }).toFloat()

/** Ground and colors as the background style [name] has them. */
private fun of(name: String): Map<String, Long> = BgStyles.indexOf(name).let { i -> require(i >= 0) { "no style $name" }; BgStyles.get(i).colors }
    .let { c -> mapOf("ground" to c[0].toLong(), "ground2" to c[0].toLong(), "c1" to c[1].toLong(), "c2" to c[2].toLong(), "c3" to c[1].toLong()) }

private fun hues(ground: Long, c1: Long, c2: Long, c3: Long, vararg more: Pair<String, Number>) =
    (mapOf<String, Number>("ground" to ground, "ground2" to ground, "c1" to c1, "c2" to c2, "c3" to c3) + more).mapValues { 0xFF000000 or it.value.toLong() }

private fun s(name: String, shape: Number, grid: Int, move: Int, vararg p: Pair<String, Number>, colors: Map<String, Long> = of(name)) =
    com.subspace.stickerlab.data.v(name, SHAPE_PATTERN, "shape" to shape, "grid" to grid, "move" to move, *p, colors = colors)

private fun l(name: String, joined: Int, grid: Int, move: Int, vararg p: Pair<String, Number>, colors: Map<String, Long> = of(name)) =
    com.subspace.stickerlab.data.v(name, LINE_PATTERN, "connect" to joined, "grid" to grid, "move" to move, *p, colors = colors)

private const val rows = 0; private const val columns = 1; private const val net = 2; private const val diagonals = 3; private const val zigzag = 4; private const val triangles = 5
private const val comb = 6; private const val nearest = 7; private const val random = 8; private const val path = 9; private const val middle = 10; private const val circuit = 11
/** Line forms. */
private const val curved = 1; private const val wavy = 2; private const val stepped = 3; private const val garland = 4
/** Line looks. */
private const val dashed = 1; private const val dotted = 2; private const val glowing = 3; private const val tapered = 4
/** Line animations. */
private const val draws = 1; private const val dashes = 2; private const val light = 3; private const val pulses = 4; private const val comes = 5

internal val patternVariants: List<FxFamily> by lazy {
    listOf(
        family(
            SHAPE_PATTERN,
            // the plain ones of the Cute page, built from settings
            s("Hearts", heart, brick, still, "grow" to beat, "colors" to one),
            s("Floating hearts", heart, brick, rise, "vary" to 0.5f, "jitter" to 0.4f, "colors" to any),
            s("Heartbeat", heart, rowsGrid, still, "grow" to beat, "growBy" to 0.9f, "size" to 0.5f, "colors" to one),
            s("Stars", star, brick, still, "spin" to swing, "colors" to two),
            s("Twinkling stars", star, scattered, still, "colors" to twinkle, "vary" to 0.5f, "colorRuns" to 2),
            s("Spinning stars", star, rowsGrid, still, "spin" to spin, "colors" to two),
            s("Bouncing stars", star, rowsGrid, bounce, "order" to 2, "colors" to two),
            s("Soft stars", star, scattered, drift, "size" to 0.25f, "colors" to any, "vary" to 0.6f, "power" to 0.35f),
            s("Triangles pop", triangle, rowsGrid, still, "grow" to pop, "colors" to two, "order" to 4),
            s("Plus signs", plus, rowsGrid, still, "spin" to swing, "spinBy" to 90, "colors" to one),
            s("Crosses", plus, brick, still, "turn" to 45, "grow" to pulse, "colors" to two),
            s("Diamond sparkle", sparkle, scattered, still, "grow" to pop, "order" to 4, "colors" to any),
            s("Moons", moon, brick, still, "spin" to swing, "colors" to one),
            s("Flowers", flower, brick, still, "spin" to spin, "colors" to two),
            s("Smileys", circle, brick, sway, "order" to 1, "face" to 1, "size" to 0.5f, "colors" to one),
            s("Spinning squares", square, rowsGrid, still, "spin" to bothWays, "colors" to one),
            s("Rings", ring, rowsGrid, still, "grow" to swell, "colors" to one),
            s("Clovers", shape("Clover"), rowsGrid, still, "spin" to swing, "colors" to one),
            s("Raindrops", drop, brick, fall, "gridY" to 1.3f, "colors" to one, "power" to 0.7f),
            s("Sparkles", sparkle, scattered, still, "colors" to twinkle, "colorRuns" to 2, "vary" to 0.6f),
            s("Happy faces", circle, honey, bounce, "face" to 5, "size" to 0.55f, "power" to 0.3f, "order" to 4, "colors" to two, colors = of("Happy faces") + ("c2" to 0xFFFF9EC4)),
            s("Bear faces", bear, brick, sway, "order" to 1, "face" to 1, "size" to 0.6f, "shapeSize" to 1.2f, "colors" to one),
            s("Kawaii clouds", cloud, brick, drift, "face" to 1, "size" to 0.7f, "gridX" to 1.2f, "colors" to one, "power" to 0),
            s("Ghosts", ghost, brick, sway, "face" to 3, "size" to 0.6f, "order" to 1, "colors" to one),
            s("Jelly beans", shape("Capsule"), scattered, fall, "anyTurn" to 1, "gloss" to 1, "colors" to any),
            s("Sprinkles", shape("Capsule"), scattered, still, "anyTurn" to 1, "size" to 0.15f, "colors" to rainbow, "shapeSize" to 0.9f),
            s("Bubble float", circle, scattered, rise, "style" to 1, "gloss" to 1, "vary" to 0.7f, "colors" to any),
            s("Soft polka", circle, brick, still, "grow" to swell, "growBy" to 0.35f, "colors" to one),
            s("Falling petals", drop, scattered, fall, "spin" to spin, "vary" to 0.4f, "anyTurn" to 1, "size" to 0.25f, "colors" to any),
            s("Heartbeat grid", heart, rowsGrid, still, "grow" to beat, "order" to 3, "size" to 0.25f, "colors" to one),
            s("Snowflakes", shape("Snowflake"), scattered, fall, "spin" to bothWays, "vary" to 0.6f, "colors" to one),
            s("Confetti fall", shape("Confetti"), scattered, fall, "spin" to spin, "turns" to 3, "anyTurn" to 1, "colors" to rainbow, "size" to 0.22f),
            // new ones
            s("Cat parade", cat, rowsGrid, drift, "face" to 5, "size" to 0.6f, "gridY" to 1.1f, "colors" to three, colors = hues(0xBFE3FF, 0xFFB35C, 0xFFFFFF, 0x8A8FA8)),
            s("Paw prints", paw, scattered, slant, "spin" to ahead, "size" to 0.35f, "colors" to one, "speed" to -1, "power" to 0.7f, colors = hues(0xFFF1DC, 0xD9A06B, 0xD9A06B, 0xD9A06B)),
            s("Sleepy bunnies", bunny, brick, sway, "order" to 1, "face" to 2, "size" to 0.65f, "shapeSize" to 1.2f, "back" to 2, "colors" to two, colors = hues(0xD8C8FF, 0xFFFFFF, 0xFFD6E6, 0xFFFFFF, "ground2" to 0xFFD6E6)),
            s("Hearts and stars", heart, rowsGrid, bounce, "shape2" to star + 1, "order" to 5, "colors" to two, colors = hues(0xFFF3C4, 0xFF5D8F, 0xFFB52E, 0x7FD0FF)),
            s("Changing places", heart, rowsGrid, swap, "shape2" to star + 1, "order" to 4, "colors" to two, "size" to 0.45f, colors = hues(0xC9F2E0, 0xFF7AA8, 0xFFC247, 0x7F8CFF)),
            s("Candy wave", circle, honey, wave, "gloss" to 1, "colors" to rainbow, "size" to 0.25f, "shapeSize" to 1.15f, colors = hues(0xFFFFFF, 0xFF5D8F, 0xFFB52E, 0x7FD0FF)),
            s("Flower wheel", flower, rings, drift, "spin" to spin, "colors" to byRow, "size" to 0.4f, colors = hues(0xFFE9F2, 0xFF7AB6, 0xFFC247, 0x9A7BFF)),
            s("Sunflower hearts", heart, spiral, rise, "colors" to run, "spin" to ahead, "size" to 0.2f, "shapeSize" to 1.2f, colors = hues(0x2B1030, 0xFF3D7F, 0xFFB35C, 0xFFE9F2)),
            s("Star tunnel", star, spiral, fall, "spin" to spin, "colors" to run, "size" to 0.25f, "speed" to -1, colors = hues(0x101033, 0xFFE27A, 0x7FD0FF, 0xFF7AD0)),
            s("Sticker stars", star, quincunx, still, "style" to 2, "shade" to 0.7f, "spin" to wiggle, "colors" to three, "size" to 0.5f, "edgeW" to 0.7f, colors = hues(0x7FD8C8, 0xFFE27A, 0xFF8FB8, 0x8FB8FF, "edge" to 0xFFFFFF)),
            s("Checkered bears", bear, rowsGrid, still, "face" to 5, "back" to 4, "grow" to inTurn, "growBy" to 0.25f, "size" to 0.5f, "colors" to one, colors = hues(0xFFF7EC, 0xB9805A, 0xB9805A, 0xB9805A, "ground2" to 0xFFDDB8)),
            s("Pop hexagons", hexagon, honey, still, "turn" to 0, "grow" to pop, "order" to 3, "colors" to run, "shapeSize" to 1.3f, colors = hues(0x24204A, 0xFF5D8F, 0xFFC247, 0x3DD0C8)),
            s("Pastel sky", cloud, scattered, drift, "shape2" to star + 1, "mix" to 2, "back" to 2, "vary" to 0.5f, "colors" to any, "power" to 0.35f, colors = hues(0xA8D8FF, 0xFFFFFF, 0xFFF3B0, 0xFFE0F0, "ground2" to 0xFFE0F0)),
            s("Diamond mirror", diamond, quincunx, still, "grow" to swell, "colors" to gradient, "size" to 0.25f, "shapeSize" to 1.3f, colors = hues(0x1A1238, 0x7FE8FF, 0xB48CFF, 0xFF7AD0)),
        ),
        family(
            LINE_PATTERN,
            // the backgrounds made of joined places, built from settings
            l("Constellations", nearest, scattered, orbit, "power" to 0.3f, "joint" to star + 1, "colors" to one),
            l("Hex network", comb, rowsGrid, still, "lineMove" to pulses, "order" to 4, "joint" to circle + 1, "jointSize" to 0.3f, "colors" to one),
            l("Circuit traces", circuit, rowsGrid, still, "lineMove" to light, "order" to 4, "joint" to ring + 1, "jointSize" to 0.3f, "size" to 0.2f, "colors" to one),
            l("String lights", rows, rowsGrid, still, "form" to garland, "bend" to 0.6f, "joint" to circle + 1, "jointSize" to 0.8f, "jointSame" to 1, "colors" to three, "size" to 0.35f, "gridY" to 1.2f, "grow" to pulse, "order" to 5),
            l("Truchet arcs", random, rowsGrid, still, "form" to curved, "bend" to 0.8f, "lineW" to 3, "joint" to 0, "size" to 0.2f, "colors" to one),
            l("Neural net", triangles, scattered, still, "lineMove" to light, "order" to 4, "joint" to circle + 1, "colors" to one, "size" to 0.4f),
            l("Zigzag lines", zigzag, rowsGrid, drift, "joint" to 0, "lineW" to 3, "size" to 0.2f, "colors" to byRow),
            l("Grid lines", net, rowsGrid, still, "joint" to 0, "colors" to one),
            l("Molecules", random, honey, sway, "power" to 0.3f, "lineW" to 2, "joint" to circle + 1, "jointSize" to 1.1f, "jointSame" to 1, "colors" to any),
            l("Wavy stripes", rows, rowsGrid, wave, "form" to wavy, "joint" to 0, "lineW" to 4, "size" to 0.25f, "colors" to two),
            // new ones
            l("Heart garland", rows, rowsGrid, sway, "form" to garland, "power" to 0.2f, "joint" to heart + 1, "jointSize" to 1.2f, "size" to 0.4f, "colors" to one, colors = hues(0xFFE9F2, 0xB9805A, 0xB9805A, 0xB9805A, "jointC" to 0xFF5D8F)),
            l("Neon honeycomb", comb, rowsGrid, still, "lineStyle" to glowing, "lineMove" to pulses, "order" to 3, "joint" to 0, "colors" to gradient, colors = hues(0x0C0A1E, 0x3DFFD0, 0x5D8FFF, 0xFF4FD0)),
            l("One long way", path, rowsGrid, still, "lineMove" to dashes, "lineW" to 2.5f, "joint" to 0, "size" to 0.2f, "colors" to one, colors = hues(0xFFF3C4, 0xFF8A3D, 0xFF8A3D, 0xFF8A3D)),
            l("Spider web", net, rings, still, "size" to 0.2f, "gridX" to 0.6f, "joint" to 0, "colors" to one, "lineMove" to pulses, colors = hues(0x16161E, 0xD8DCE8, 0xD8DCE8, 0xD8DCE8)),
            l("Dream catcher", diagonals, spiral, drift, "size" to 0.2f, "joint" to circle + 1, "jointSize" to 0.4f, "colors" to run, colors = hues(0x2A1A3E, 0xFFC247, 0xFF7AB6, 0x7FD0FF)),
            l("Star map", nearest, scattered, still, "lineMove" to draws, "order" to 4, "lineStyle" to dotted, "joint" to sparkle + 1, "jointSize" to 0.9f, "grow" to pulse, "colors" to one, "back" to 2, colors = hues(0x0A1030, 0x9FB8FF, 0x9FB8FF, 0x9FB8FF, "ground2" to 0x3A2A6E)),
            l("Woven loops", net, brick, orbit, "form" to wavy, "bend" to 0.7f, "lineW" to 2.5f, "joint" to 0, "colors" to two, colors = hues(0xFFF7EC, 0x3DA5C4, 0xFF8A5B, 0x3DA5C4)),
            l("Signal lines", columns, rowsGrid, still, "lineMove" to light, "lineRuns" to 2, "joint" to square + 1, "jointSize" to 0.25f, "size" to 0.15f, "colors" to one, colors = hues(0x06140E, 0x1F6B4A, 0x1F6B4A, 0x1F6B4A, "jointC" to 0x1F6B4A, "light" to 0x8CFFC8)),
            l("Laser show", middle, rings, drift, "size" to 0.9f, "lineStyle" to glowing, "joint" to 0, "colors" to rainbow, colors = hues(0x08040F, 0xFF3DD0, 0x3DFFB0, 0x5D8FFF)),
            l("Bouncing net", triangles, rowsGrid, bounce, "joint" to circle + 1, "jointSame" to 1, "colors" to gradient, colors = hues(0xF3F6FA, 0xFF5D8F, 0x9A7BFF, 0x3DA5FF)),
            l("Stitches", rows, brick, still, "lineStyle" to dashed, "lineMove" to dashes, "lineW" to 2, "joint" to plus + 1, "jointSize" to 0.5f, "colors" to byRow, "size" to 0.25f),
            l("Snowy branches", triangles, honey, still, "lineStyle" to tapered, "lineMove" to comes, "order" to 4, "joint" to 0, "lineW" to 2.5f, "colors" to one, "size" to 0.25f, colors = hues(0x7FB4D8, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF)),
        ),
    )
}

/** The Background styles that are variants of Shape pattern and Line pattern: they stay the drawings they are. */
object PatternStyles {
    private val lineNames = listOf(
        "Constellations", "Hex network", "Circuit traces", "Circuit board", "Circuit pulses", "String lights", "Truchet arcs", "Truchet maze", "Truchet tubes", "Neural net", "Molecules",
        "Zigzag lines", "Grid lines", "Wavy stripes", "Stitches", "Sine lines", "Wavy grid", "Breathing grid", "Warped grid", "Graph paper", "Cable bundles", "Yarn tangle", "Laser floor",
    )
    private fun variant(i: Int) = BgStyles.get(i).let { st ->
        FxVariant(st.name, EffectType.BACKGROUND, mapOf("style" to i.toFloat()), mapOf("c1" to st.colors[0], "c2" to st.colors[1], "c3" to st.colors[2]))
    }
    private val byHead: Map<EffectType, List<FxVariant>> by lazy {
        val cute = BgPages.of(FxPage.BG_CUTE)
        mapOf(SHAPE_PATTERN to BgStyles.styles.indices.filter { BgStyles.get(it).cat in cute }.map(::variant), LINE_PATTERN to lineNames.map { BgStyles.indexOf(it) }.filter { it >= 0 }.map(::variant))
    }

    /** The styles that are variants of [head]: the ones it has a setting of that name for are only listed as that. */
    fun of(head: EffectType): List<FxVariant> {
        val built = patternVariants.firstOrNull { it.head == head }?.variants.orEmpty().map { it.name }.toSet()
        return byHead[head].orEmpty().filter { it.name !in built }
    }

    /** The main effect Background style [i] is a variant of; null = of none. */
    fun head(i: Int): EffectType? = byHead.entries.firstOrNull { (_, l) -> l.any { it.params["style"] == i.toFloat() } }?.key
}
