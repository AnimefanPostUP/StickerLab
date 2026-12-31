package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Path
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

private fun px(deg: Float, r: Float) = cos(deg / 360f * TAU) * r
private fun py(deg: Float, r: Float) = sin(deg / 360f * TAU) * r

/** A polygon of [n] corners at radius [r], the first one at [rot] degrees (-90 = up). */
internal fun ngon(n: Int, r: Float = 96f, rot: Float = -90f, x: Float = 0f, y: Float = 0f): String =
    StringBuilder("M").apply { for (i in 0 until n) { val a = rot + 360f * i / n; append(" ${x + px(a, r)} ${y + py(a, r)}") }; append(" Z") }.toString()

/** A star of [n] points between the radii [ro] and [ri]. */
internal fun nstar(n: Int, ro: Float, ri: Float, rot: Float = -90f, x: Float = 0f, y: Float = 0f): String =
    StringBuilder("M").apply { for (i in 0 until n * 2) { val a = rot + 180f * i / n; val r = if (i % 2 == 0) ro else ri; append(" ${x + px(a, r)} ${y + py(a, r)}") }; append(" Z") }.toString()

/** The line from every [step]th of [n] corners to the next, till all are joined. */
private fun joined(n: Int, step: Int, r: Float): String {
    val out = StringBuilder(); val done = BooleanArray(n)
    for (s in 0 until n) if (!done[s]) { out.append(if (out.isEmpty()) "M" else " M"); var i = s; do { done[i] = true; out.append(" ${px(-90f + 360f * i / n, r)} ${py(-90f + 360f * i / n, r)}"); i = (i + step) % n } while (i != s); out.append(" Z") }
    return out.toString()
}

/** A polygon whose corners are rounded over [k] (0..0.5) of its sides. */
private fun roundGon(n: Int, r: Float, k: Float, rot: Float = -90f): String {
    fun at(i: Int) = (rot + 360f * i / n).let { px(it, r) to py(it, r) }
    val out = StringBuilder()
    for (i in 0 until n) {
        val (ax, ay) = at(i - 1); val (bx, by) = at(i); val (cx, cy) = at(i + 1)
        out.append(if (i == 0) "M" else " L").append(" ${bx + (ax - bx) * k} ${by + (ay - by) * k} Q $bx $by ${bx + (cx - bx) * k} ${by + (cy - by) * k}")
    }
    return out.append(" Z").toString()
}

/** A polygon with bent sides: [bulge] of a side's length outward (inward below 0). */
private fun bentGon(n: Int, r: Float, bulge: Float, rot: Float = -90f): String {
    val side = 2f * r * sin(PI.toFloat() / n); val mid = r * cos(PI.toFloat() / n) + 2f * bulge * side
    return StringBuilder("M ${px(rot, r)} ${py(rot, r)}").apply { for (i in 0 until n) { val a = rot + 360f * i / n; append(" Q ${px(a + 180f / n, mid)} ${py(a + 180f / n, mid)} ${px(a + 360f / n, r)} ${py(a + 360f / n, r)}") }; append(" Z") }.toString()
}

private fun arcOf(r: Float, from: Float, sweep: Float, x: Float = 0f, y: Float = 0f): String =
    StringBuilder("M").apply { val n = (abs(sweep) / 6f).toInt().coerceAtLeast(3); for (i in 0..n) { val a = from + sweep * i / n; append(" ${x + px(a, r)} ${y + py(a, r)}") } }.toString()

private fun pieceOf(r0: Float, r1: Float, from: Float, sweep: Float, x: Float = 0f, y: Float = 0f): String = StringBuilder("M").apply {
    val n = (abs(sweep) / 5f).toInt().coerceAtLeast(3)
    for (i in 0..n) { val a = from + sweep * i / n; append(" ${x + px(a, r1)} ${y + py(a, r1)}") }
    if (r0 <= 0f) append(" $x $y") else for (i in n downTo 0) { val a = from + sweep * i / n; append(" ${x + px(a, r0)} ${y + py(a, r0)}") }
    append(" Z")
}.toString()

/** A closed line around the middle: its radius at angle 0..TAU. */
private fun ringOf(n: Int = 240, f: (Float) -> Float): String =
    StringBuilder("M").apply { for (i in 0 until n) { val a = TAU * i / n; append(" ${cos(a) * f(a)} ${sin(a) * f(a)}") }; append(" Z") }.toString()

/** A closed curve: its place at 0..TAU. */
private fun closed(n: Int = 360, f: (Float) -> Pair<Float, Float>): String =
    StringBuilder("M").apply { for (i in 0 until n) { val (x, y) = f(TAU * i / n); append(" $x $y") }; append(" Z") }.toString()

private fun corners(vararg xy: Float): String = "M " + xy.joinToString(" ") + " Z"

/** Three hundred plain geometric ones for [ParticleShapes]: the same rules (never reorder or remove one). 100 units = the radius. */
internal fun geometricParticleShapes(): List<ParticleShapes.Def> {
    val out = ArrayList<ParticleShapes.Def>()
    var cat = ""
    fun add(name: String, ex: Float = 1.05f, ey: Float = 1.05f, draw: ShapePen.() -> Unit) { out += ParticleShapes.Def(name, cat, ex, ey) { c, p, r -> ShapePen(c, p, r).draw() } }
    fun solid(name: String, d: String, ex: Float = 1.05f, ey: Float = 1.05f) = add(name, ex, ey) { fill(d) }
    fun lined(name: String, d: String, w: Float, ex: Float = 1.05f, ey: Float = 1.05f, round: Boolean = true) = add(name, ex, ey) { line(d, w, round = round) }
    /** [d] without the lines [cut], [w] wide. */
    fun cut(name: String, d: String, cut: String, w: Float = 11f) = add(name) { fill(d, lines(cut, w, false)) }
    fun ShapePen.inside(d: String, f: ShapePen.() -> Unit) { c.save(); c.clipPath(path(d)); f(); c.restore() }
    fun ShapePen.erase(f: ShapePen.() -> Unit) { p.blendMode = BlendMode.DST_OUT; f(); p.blendMode = null }
    /** From the middle to each of [n] corners. */
    fun spokes(n: Int, r: Float = 130f, rot: Float = -90f) = (0 until n).joinToString(" ") { "M 0 0 L ${px(rot + 360f * it / n, r)} ${py(rot + 360f * it / n, r)}" }
    /** The sides of a polygon in [parts] dashes each. */
    fun dashes(n: Int, r: Float, parts: Int, rot: Float) = (0 until n).joinToString(" ") { i ->
        val ax = px(rot + 360f * i / n, r); val ay = py(rot + 360f * i / n, r); val bx = px(rot + 360f * (i + 1) / n, r); val by = py(rot + 360f * (i + 1) / n, r)
        (0 until parts).joinToString(" ") { q -> val a = (q + 0.2f) / parts; val b = (q + 0.8f) / parts; "M ${ax + (bx - ax) * a} ${ay + (by - ay) * a} L ${ax + (bx - ax) * b} ${ay + (by - ay) * b}" }
    }
    val square = "R -90 -90 90 90"; val diamond = ngon(4)

    cat = "Polygons"
    solid("Golden rectangle upright", "R -59 -96 59 96", 0.7f); solid("Sloped bar", corners(-97f, -42f, 97f, 6f, 97f, 42f, -97f, 42f), 1.05f, 0.5f); solid("Dodecagon", ngon(12))
    solid("Triangle up", ngon(3, 100f)); solid("Triangle down", ngon(3, 100f, 90f))
    solid("Flat triangle", corners(-98f, 40f, 0f, -40f, 98f, 40f), 1.05f, 0.5f); solid("Tall triangle", corners(-42f, 96f, 0f, -96f, 42f, 96f), 0.5f)
    solid("Right triangle", corners(-86f, -86f, 86f, 86f, -86f, 86f)); solid("Slanted triangle", corners(-96f, 62f, 58f, -70f, 96f, 62f))
    solid("Bar", "R -96 -28 96 28", 1.05f, 0.4f); solid("Upright bar", "R -28 -96 28 96", 0.4f); solid("Long bar", "R -98 -11 98 11", 1.05f, 0.3f)
    solid("Golden rectangle", "R -96 -59 96 59", 1.05f, 0.7f)
    solid("Slim diamond", corners(0f, -98f, 38f, 0f, 0f, 98f, -38f, 0f), 0.5f); solid("Wide diamond", corners(0f, -52f, 98f, 0f, 0f, 52f, -98f, 0f), 1.05f, 0.6f)
    solid("Long hexagon", corners(-98f, 0f, -62f, -42f, 62f, -42f, 98f, 0f, 62f, 42f, -62f, 42f), 1.05f, 0.5f); solid("Upright hexagon", ngon(6)); solid("Turned octagon", ngon(8))
    solid("House", corners(-78f, 90f, -78f, -18f, 0f, -92f, 78f, -18f, 78f, 90f)); solid("Dart", corners(0f, -96f, 82f, 88f, 0f, 42f, -82f, 88f))
    solid("Right trapezoid", corners(-90f, -70f, 30f, -70f, 90f, 70f, -90f, 70f)); solid("Steep trapezoid", corners(-34f, -92f, 34f, -92f, 74f, 92f, -74f, 92f))
    solid("Cut square", corners(-88f, -88f, 30f, -88f, 88f, -30f, 88f, 88f, -88f, 88f)); solid("Two corners cut", corners(-88f, -88f, 26f, -88f, 88f, -26f, 88f, 88f, -26f, 88f, -88f, 26f))
    solid("Long octagon", corners(-60f, -50f, 60f, -50f, 97f, -22f, 97f, 22f, 60f, 50f, -60f, 50f, -97f, 22f, -97f, -22f), 1.05f, 0.6f)

    cat = "Rounded"
    solid("Soft triangle", roundGon(3, 112f, 0.24f)); solid("Soft diamond", roundGon(4, 108f, 0.22f)); solid("Soft pentagon", roundGon(5, 104f, 0.25f)); solid("Soft hexagon", roundGon(6, 102f, 0.28f)); solid("Soft bar", "B -96 -34 96 34 14", 1.05f, 0.5f)
    solid("Bulging triangle", bentGon(3, 98f, 0.14f)); solid("Bulging square", bentGon(4, 98f, 0.13f, -45f)); solid("Bulging pentagon", bentGon(5, 98f, 0.09f))
    solid("Hollow-sided square", bentGon(4, 100f, -0.13f, -45f)); solid("Hollow-sided triangle", bentGon(3, 102f, -0.09f)); solid("Hollow-sided hexagon", bentGon(6, 100f, -0.14f))
    solid("Upright capsule", "B -40 -97 40 97 40", 0.5f); solid("Slim capsule", "B -97 -20 97 20 20", 1.05f, 0.4f); solid("Fat pill", "B -97 -64 97 64 64", 1.05f, 0.75f)
    solid("One round corner", "M -88 88 L -88 -88 -50 -88 C 40 -88 88 -40 88 50 L 88 88 Z"); solid("Round-topped block", "M -84 90 L -84 -6 C -84 -118 84 -118 84 -6 L 84 90 Z")
    solid("Leaf square", "M -88 -88 L 6 -88 Q 88 -88 88 -6 L 88 88 -6 88 Q -88 88 -88 6 Z"); solid("Drop square", "M -92 -92 L 0 -92 C 122 -92 122 92 0 92 C -122 92 -92 0 -92 -92 Z")
    solid("Pointed oval", "M 0 -98 Q 88 0 0 98 Q -88 0 0 -98 Z", 0.55f); solid("Egg", "M 0 -97 C 46 -97 74 -20 74 26 C 74 122 -74 122 -74 26 C -74 -20 -46 -97 0 -97 Z", 0.85f)
    solid("Barrel", "M -52 -90 L 52 -90 Q 98 0 52 90 L -52 90 Q -98 0 -52 -90 Z", 0.85f); solid("Spool", "M -84 -90 L 84 -90 Q 8 0 84 90 L -84 90 Q -8 0 -84 -90 Z")
    solid("Bean", "M -40 -76 C 10 -110 100 -70 92 14 C 84 92 -10 108 -62 72 C -108 36 -84 -6 -44 -4 C -12 -2 -14 -20 -34 -30 C -56 -42 -62 -62 -40 -76 Z")
    solid("Peanut", ringOf { 66f + 30f * cos(2f * it) }, 1.05f, 0.75f); solid("Blob", ringOf { 78f + 11f * sin(2f * it + 0.7f) + 7f * sin(3f * it + 2f) + 3f * cos(5f * it) })

    cat = "Frames"
    lined("Thin triangle frame", ngon(3, 92f), 7f); lined("Thin square frame", "R -88 -88 88 88", 7f); lined("Thin pentagon frame", ngon(5, 92f), 7f); lined("Thin hexagon frame", ngon(6, 93f), 7f); lined("Thin octagon frame", ngon(8, 93f, 22.5f), 7f)
    lined("Bold triangle frame", ngon(3, 78f), 34f, round = false, ex = 1.25f, ey = 1.25f); lined("Bold square frame", "R -72 -72 72 72", 36f, round = false); lined("Bold pentagon frame", ngon(5, 78f), 34f, round = false); lined("Bold hexagon frame", ngon(6, 80f), 32f, round = false); lined("Bold octagon frame", ngon(8, 82f, 22.5f), 30f, round = false)
    lined("Diamond frame", ngon(4, 88f), 16f, round = false, ex = 1.1f, ey = 1.1f); lined("Pentagon frame", ngon(5, 88f), 17f)
    lined("Double square frame", "R -88 -88 88 88 R -58 -58 58 58", 9f); lined("Double diamond frame", ngon(4, 94f) + " " + ngon(4, 60f), 9f); lined("Double hexagon frame", ngon(6, 92f) + " " + ngon(6, 62f), 9f); lined("Double triangle frame", ngon(3, 92f) + " " + ngon(3, 48f), 9f)
    lined("Rounded frame", "B -84 -84 84 84 40", 15f); lined("Capsule frame", "B -90 -38 90 38 38", 13f, 1.05f, 0.5f); lined("Oval frame", "E 0 0 90 54", 13f, 1.05f, 0.65f); lined("Rectangle frame", "R -90 -52 90 52", 13f, 1.05f, 0.65f, round = false)
    lined("Dashed square", dashes(4, 122f, 4, 45f), 13f, round = false); lined("Dashed triangle", dashes(3, 94f, 4, -90f), 13f, round = false); lined("Dashed hexagon", dashes(6, 92f, 2, -90f), 13f, round = false)
    lined("Square corners", "M -88 -44 L -88 -88 -44 -88 M 44 -88 L 88 -88 88 -44 M 88 44 L 88 88 44 88 M -44 88 L -88 88 -88 44", 14f, round = false); lined("Diamond corners", "M -30 -64 L 0 -94 30 -64 M 64 -30 L 94 0 64 30 M 30 64 L 0 94 -30 64 M -64 30 L -94 0 -64 -30", 14f)

    cat = "Shapes in shapes"
    solid("Square in a square", "$square R -64 -64 64 64 R -38 -38 38 38"); solid("Diamond in a square", square + " " + ngon(4, 84f)); solid("Square in a diamond", "$diamond R -40 -40 40 40"); solid("Circle in a square", "$square O 0 0 74"); solid("Square in a circle", "O 0 0 96 R -58 -58 58 58")
    solid("Triangle in a circle", "O 0 0 96 " + ngon(3, 80f)); solid("Circle in a triangle", ngon(3, 104f) + " O 0 0 40"); solid("Hexagon in a circle", "O 0 0 97 " + ngon(6, 80f)); solid("Circle in a hexagon", ngon(6, 98f) + " O 0 0 66"); solid("Triangle in a triangle", ngon(3, 104f) + " " + ngon(3, 46f, 90f))
    solid("Triangle in a square", square + " " + corners(-66f, 64f, 0f, -64f, 66f, 64f)); solid("Star in a circle", "O 0 0 97 " + nstar(5, 82f, 34f)); solid("Star in a square", square + " " + nstar(5, 84f, 34f, y = 6f)); solid("Diamond in a circle", "O 0 0 96 " + ngon(4, 82f))
    solid("Plus in a circle", "O 0 0 96 M -14 -62 L 14 -62 14 -14 62 -14 62 14 14 14 14 62 -14 62 -14 14 -62 14 -62 -14 -14 -14 Z")
    lined("Three nested squares", "R -91 -91 91 91 R -60 -60 60 60 R -29 -29 29 29", 10f, round = false); lined("Three nested triangles", ngon(3, 98f) + " " + ngon(3, 64f) + " " + ngon(3, 30f), 9f, round = false, ex = 1.12f, ey = 1.12f); lined("Three nested diamonds", ngon(4, 94f) + " " + ngon(4, 63f) + " " + ngon(4, 32f), 9f, round = false); lined("Three nested hexagons", ngon(6, 92f) + " " + ngon(6, 62f) + " " + ngon(6, 32f), 9f)
    add("Turning squares") { for (i in 0 until 6) line(ngon(4, 95f * 0.8f.pow(i), -45f + 15f * i), 5f) }; add("Turning triangles") { for (i in 0 until 7) line(ngon(3, 95f * 0.8f.pow(i), -90f + 13f * i), 5f) }; add("Turning hexagons") { for (i in 0 until 6) line(ngon(6, 95f * 0.84f.pow(i), 11f * i), 5f) }
    solid("Three circles in one", "O 0 0 97 O 0 -48 38 O 42 26 38 O -42 26 38"); solid("Four circles in one", "O 0 0 97 O 0 -52 32 O 52 0 32 O 0 52 32 O -52 0 32"); add("Dot in a frame") { line("R -84 -84 84 84", 14f, round = false); fill("O 0 0 36") }

    cat = "Cut shapes"
    cut("Square split upright", square, "M 0 -100 L 0 100", 16f); cut("Square split slanted", square, "M -100 100 L 100 -100", 16f); cut("Square in four", square, "M 0 -100 L 0 100 M -100 0 L 100 0", 14f); cut("Square in triangles", square, "M -100 -100 L 100 100 M -100 100 L 100 -100", 12f)
    cut("Square in nine", square, "M -30 -100 L -30 100 M 30 -100 L 30 100 M -100 -30 L 100 -30 M -100 30 L 100 30", 11f); cut("Diamond in four", diamond, "M 0 -100 L 0 100 M -100 0 L 100 0", 12f); cut("Diamond in stripes", diamond, "M -100 -50 L 100 -50 M -100 0 L 100 0 M -100 50 L 100 50", 12f)
    cut("Triangle in four", ngon(3, 104f), "${ngon(3, 52f, 90f)}", 10f); cut("Triangle in three", ngon(3, 104f), spokes(3), 12f); cut("Hexagon in six", ngon(6, 97f), spokes(6), 11f); cut("Cube", ngon(6, 97f), spokes(3, rot = 90f), 11f); cut("Hexagon split", ngon(6, 97f), "M -100 0 L 100 0", 18f)
    cut("Pentagon in five", ngon(5, 98f), spokes(5), 11f); cut("Octagon in eight", ngon(8, 97f, 22.5f), spokes(8, rot = 22.5f), 10f)
    solid("Square with a hole", "$square O 0 0 36"); solid("Square with a diamond hole", square + " " + ngon(4, 64f)); solid("Diamond with a hole", "$diamond O 0 0 32"); solid("Triangle with a hole", ngon(3, 104f) + " O 0 6 25"); solid("Hexagon with a hole", ngon(6, 97f) + " O 0 0 34"); solid("Hexagon with a star hole", ngon(6, 97f) + " " + nstar(6, 66f, 34f))
    add("Square with bitten corners") { fill(square, path("O -90 -90 46 O 90 -90 46 O 90 90 46 O -90 90 46")) }; add("Square with bitten sides") { fill(square, path("O 0 -96 40 O 0 96 40 O -96 0 40 O 96 0 40")) }
    solid("Slipped square", "R -96 -86 56 -4 R -56 4 96 86"); solid("Sliced square", "R -88 -90 88 -44 R -88 -32 88 2 R -88 14 88 38 R -88 50 88 66 R -88 78 88 88"); solid("Stepped pyramid", "R -26 -84 26 -42 R -58 -42 58 0 R -78 0 78 42 R -98 42 98 84")

    cat = "Arcs & pieces"
    lined("Thin arc", arcOf(92f, -150f, 120f, 0f, 48f), 8f, 1f, 0.6f); lined("Bold arc", arcOf(84f, -150f, 120f, 0f, 60f), 34f, 1.05f, 0.7f); solid("Quarter ring", pieceOf(70f, 180f, -90f, 90f, -90f, 90f)); add("Tapered ring") { fill("O 0 0 94", path("O 14 -14 72")) }
    add("Rainbow arcs") { for (r in listOf(90f, 64f, 38f)) line(arcOf(r, 180f, 180f, 0f, 42f), 14f, round = false) }; add("Quarter rainbow") { for (r in listOf(168f, 126f, 84f, 42f)) line(arcOf(r, -90f, 90f, -84f, 84f), 18f, round = false) }
    lined("Facing arcs", arcOf(88f, -50f, 100f) + " " + arcOf(88f, 130f, 100f), 18f); lined("Four arcs", (0..3).joinToString(" ") { arcOf(86f, it * 90f - 28f, 56f) }, 18f); lined("Arcs in turn", (0..5).joinToString(" ") { arcOf(if (it % 2 == 0) 90f else 58f, it * 60f - 24f, 48f) }, 13f)
    lined("Back-to-back arcs", arcOf(70f, 120f, 120f, 78f) + " " + arcOf(70f, -60f, 120f, -78f), 16f, 0.75f)
    add("Fat crescent") { fill("O -4 0 94", path("O 44 0 70")) }; add("Twin crescents") { fill("O 0 0 96", path("E 0 0 62 97")) }
    add("Disc cap") { fill(arcOf(98f, -160f, 140f, 0f, 62f) + " Z") }; solid("Narrow slice", pieceOf(0f, 180f, -105f, 30f, 0f, 88f), 0.6f); solid("Wide slice", pieceOf(0f, 108f, -150f, 120f, 0f, 54f), 1f, 0.65f)
    solid("Opposite slices", pieceOf(0f, 97f, -35f, 70f) + " " + pieceOf(0f, 97f, 145f, 70f)); solid("Three slices", (0..2).joinToString(" ") { pieceOf(0f, 97f, -120f + 120f * it, 60f) }); solid("Four slices", (0..3).joinToString(" ") { pieceOf(0f, 97f, 90f * it - 22.5f, 45f) })
    lined("Lens frame", "M -90 0 Q 0 -96 90 0 Q 0 96 -90 0 Z", 13f, 1.05f, 0.65f); add("Crossed lenses") { fill("M -98 0 Q 0 -60 98 0 Q 0 60 -98 0 Z"); fill("M 0 -98 Q 60 0 0 98 Q -60 0 0 -98 Z") }
    solid("Four quarter discs", pieceOf(0f, 90f, 0f, 90f, -92f, -92f) + " " + pieceOf(0f, 90f, 90f, 90f, 92f, -92f) + " " + pieceOf(0f, 90f, 180f, 90f, 92f, 92f) + " " + pieceOf(0f, 90f, 270f, 90f, -92f, 92f)); solid("Stacked half discs", (0..2).joinToString(" ") { pieceOf(0f, 60f, 180f, 180f, 0f, -34f + 62f * it) }, 0.7f)
    lined("S curve", arcOf(42f, -20f, -250f, 0f, -42f) + " " + arcOf(42f, -90f, 250f, 0f, 42f), 18f, 0.65f); add("Fan of arcs") { for (i in 0..4) line(arcOf(28f + 34f * i, -120f, 60f, 0f, 88f), 14f, round = false) }; solid("Quarter turned pair", pieceOf(0f, 92f, 180f, 90f) + " " + pieceOf(0f, 92f, 0f, 90f))

    cat = "Star shapes"
    solid("Star 3", nstar(3, 104f, 30f)); solid("Star 7", nstar(7, 97f, 50f)); solid("Star 9", nstar(9, 97f, 58f)); solid("Star 10", nstar(10, 97f, 46f)); solid("Fine star 24", nstar(24, 97f, 76f))
    solid("Needle star 4", nstar(4, 98f, 11f)); solid("Needle star 6", nstar(6, 98f, 14f)); solid("Needle star 8", nstar(8, 98f, 20f)); solid("Fat star 4", nstar(4, 98f, 50f)); solid("Fat star 6", nstar(6, 97f, 63f)); solid("Fat star 8", nstar(8, 97f, 76f))
    lined("Star 4 outline", nstar(4, 92f, 34f), 11f); lined("Star 6 outline", nstar(6, 90f, 50f), 11f); lined("Star 8 outline", nstar(8, 90f, 56f), 11f)
    lined("Pentagram", joined(5, 2, 90f), 10f); lined("Heptagram", joined(7, 2, 90f), 9f); lined("Sharp heptagram", joined(7, 3, 90f), 8f); lined("Octagram", joined(8, 3, 90f), 8f); lined("Enneagram", joined(9, 4, 90f), 7f); lined("Two squares star", joined(8, 2, 90f), 9f)
    solid("Star in a star", nstar(5, 100f, 44f) + " " + nstar(5, 70f, 30f) + " " + nstar(5, 44f, 19f)); solid("Star with a hole", nstar(5, 100f, 48f) + " O 0 0 24"); cut("Star in ten", nstar(5, 100f, 42f), spokes(5) + " " + spokes(5, rot = 90f), 7f)
    solid("Long and short star", ringOf(16) { a -> val i = (a / TAU * 16f + 0.5f).toInt(); if (i % 2 == 1) 34f else if (i % 4 == 0) 98f else 62f }); solid("Soft star", ringOf { 72f + 24f * cos(5f * it + TAU / 4f * 5f).let { v -> if (v > 0f) v.pow(1.4f) else v * 0.9f } })

    cat = "Waves & lobes"
    fun lobes(n: Int, at: Float, r: Float, core: Float = at) = add(when (n) { 3 -> "Three lobes"; 4 -> "Four lobes"; 5 -> "Five lobes"; 6 -> "Six lobes"; else -> "Eight lobes" }) { val q = path("O 0 0 $core"); for (i in 0 until n) q.op(path("O ${px(-90f + 360f * i / n, at)} ${py(-90f + 360f * i / n, at)} $r"), Path.Op.UNION); fill(q) }
    lobes(3, 46f, 48f, 30f); lobes(4, 50f, 44f, 30f); lobes(5, 58f, 38f); lobes(6, 64f, 33f); lobes(8, 70f, 27f)
    for ((n, w) in listOf(3 to "Round three-corner", 4 to "Round four-corner", 6 to "Round six-corner", 10 to "Round ten-corner")) solid(w, ringOf { a -> (82f - n * 0.4f) + (15f - n * 0.4f) * cos(n * (a + TAU / 4f)) })
    solid("Deep wave of four", ringOf { 62f + 34f * cos(4f * it) }); solid("Deep wave of six", ringOf { 66f + 30f * cos(6f * it) }); solid("Deep wave of eight", ringOf { 70f + 26f * cos(8f * it) })
    solid("Three cusps", closed { t -> 33f * (2f * cos(t) + cos(2f * t)) to 33f * (2f * sin(t) - sin(2f * t)) }); solid("Four cusps", closed { t -> 98f * cos(t).pow(3) to 98f * sin(t).pow(3) }); solid("Five cusps", closed { t -> 19.6f * (4f * cos(t) + cos(4f * t)) to 19.6f * (4f * sin(t) - sin(4f * t)) }); solid("Six cusps", closed { t -> 16.3f * (5f * cos(t) + cos(5f * t)) to 16.3f * (5f * sin(t) - sin(5f * t)) })
    solid("Rose of three", ringOf(360) { 96f * abs(cos(1.5f * (it + TAU / 4f))) }); solid("Rose of four", ringOf(360) { 97f * abs(cos(2f * it)) }); solid("Rose of five", ringOf(400) { 97f * abs(cos(2.5f * (it + TAU / 4f))) }); solid("Rose of eight", ringOf(480) { 97f * abs(cos(4f * it)) })
    lined("Wavy frame of five", ringOf { 74f + 15f * cos(5f * (it + TAU / 4f)) }, 12f); lined("Four-lobe frame", ringOf { 60f + 30f * abs(cos(2f * it)) }, 11f); lined("Six-lobe frame", ringOf { 62f + 28f * abs(cos(3f * it)) }, 10f)
    solid("Saw wheel", ringOf(720) { a -> val q = a / TAU * 12f; 70f + 27f * (q - floor(q)) }); solid("Cardioid", closed { t -> val r = 62f * (1f + cos(t)); r * cos(t) - 54f to r * sin(t) })

    cat = "Crosses & bars"
    lined("Thin plus", "M 0 -96 L 0 96 M -96 0 L 96 0", 9f, round = false); solid("Fat plus", "M -44 -96 L 44 -96 44 -44 96 -44 96 44 44 44 44 96 -44 96 -44 44 -96 44 -96 -44 -44 -44 Z"); lined("Thin X", "M -78 -78 L 78 78 M 78 -78 L -78 78", 9f, round = false); lined("Fat X", "M -62 -62 L 62 62 M 62 -62 L -62 62", 46f, round = false)
    lined("Round plus", "M 0 -72 L 0 72 M -72 0 L 72 0", 40f); lined("Round X", "M -60 -60 L 60 60 M 60 -60 L -60 60", 28f); lined("Plus frame", "M -34 -88 L 34 -88 34 -34 88 -34 88 34 34 34 34 88 -34 88 -34 34 -88 34 -88 -34 -34 -34 Z", 11f)
    solid("Long plus", "M -16 -98 L 16 -98 16 -46 66 -46 66 -14 16 -14 16 98 -16 98 -16 -14 -66 -14 -66 -46 -16 -46 Z", 0.8f); solid("Plus with a gap", "R -18 -96 18 -28 R -18 28 18 96 R -96 -18 -28 18 R 28 -18 96 18"); add("X with a gap") { around(4, 45f) { fill("R -16 -98 16 -30") } }
    solid("Stepped plus", "M -26 -96 L 26 -96 26 -60 60 -60 60 -26 96 -26 96 26 60 26 60 60 26 60 26 96 -26 96 -26 60 -60 60 -60 26 -96 26 -96 -26 -60 -26 -60 -60 -26 -60 Z"); add("Flared cross") { around(4) { fill("M 0 0 L -44 -96 44 -96 Z") } }
    solid("Plus in a square", "$square M -16 -64 L 16 -64 16 -16 64 -16 64 16 16 16 16 64 -16 64 -16 16 -64 16 -64 -16 -16 -16 Z"); cut("X in a square", square, "M -52 -52 L 52 52 M 52 -52 L -52 52", 24f)
    solid("Two bars", "R -92 -66 92 -18 R -92 18 92 66", 1.05f, 0.75f); solid("Three bars", "R -92 -84 92 -44 R -92 -20 92 20 R -92 44 92 84"); solid("Four upright bars", "R -94 -88 -62 88 R -42 -88 -10 88 R 10 -88 42 88 R 62 -88 94 88"); solid("Growing bars", "R -92 40 -56 90 R -42 0 -6 90 R 8 -44 44 90 R 58 -90 94 90")
    solid("Slanted bars", "M -98 72 L -42 -72 -12 -72 -68 72 Z M -43 72 L 13 -72 43 -72 -13 72 Z M 12 72 L 68 -72 98 -72 42 72 Z", 1.05f, 0.8f)
    solid("T shape", "M -88 -88 L 88 -88 88 -34 27 -34 27 90 -27 90 -27 -34 -88 -34 Z"); solid("L shape", "M -72 -92 L -18 -92 -18 38 76 38 76 92 -72 92 Z"); solid("U shape", "M -84 -88 L -34 -88 -34 38 34 38 34 -88 84 -88 84 88 -84 88 Z"); solid("H shape", "M -84 -92 L -34 -92 -34 -25 34 -25 34 -92 84 -92 84 92 34 92 34 25 -34 25 -34 92 -84 92 Z"); solid("Z shape", "M -92 -76 L 26 -76 26 -24 92 -24 92 76 -26 76 -26 24 -92 24 Z"); solid("Stairs", "M -92 92 L -92 46 -46 46 -46 0 0 0 0 -46 46 -46 46 -92 92 -92 92 92 Z")

    cat = "Arrows & angles"
    lined("Thin chevron", "M -46 -88 L 46 0 -46 88", 10f, 0.65f); lined("Double chevron", "M -70 -72 L 0 0 -70 72 M 4 -72 L 74 0 4 72", 20f); lined("Triple chevron", "M -84 -72 L -20 0 -84 72 M -32 -72 L 32 0 -32 72 M 20 -72 L 84 0 20 72", 14f); solid("Chevron block", "M -84 -84 L 14 -84 90 0 14 84 -84 84 -8 0 Z")
    lined("Pointed frame", "M -80 -66 L 30 -66 86 0 30 66 -80 66 Z", 13f, 1f, 0.85f); solid("Arrowhead", "M -84 -88 L 94 0 -84 88 -42 0 Z"); solid("Slim arrowhead", "M -92 -42 L 97 0 -92 42 -62 0 Z", 1.05f, 0.5f); lined("Thin arrow", "M -92 0 L 90 0 M 38 -52 L 90 0 38 52", 11f, 1.05f, 0.7f); solid("Fat arrow", "M 97 0 L 4 -90 4 -44 -92 -44 -92 44 4 44 4 90 Z")
    solid("Two-way arrow", "M 97 0 L 42 -56 42 -20 -42 -20 -42 -56 -97 0 -42 56 -42 20 42 20 42 56 Z", 1.05f, 0.65f); solid("Notched arrow", "M 97 0 L 22 -74 22 -28 -94 -28 -66 0 -94 28 22 28 22 74 Z", 1.05f, 0.85f)
    lined("Right angle", "M -70 -84 L -70 74 88 74", 24f, round = false); lined("Nested angles", "M -88 -88 L -88 88 88 88 M -46 -88 L -46 46 88 46 M -4 -88 L -4 4 88 4", 13f, round = false); lined("Facing angles", "M -28 -70 L -90 0 -28 70 M 28 -70 L 90 0 28 70", 17f)
    add("Four angles inward") { around(4) { line("M -36 -90 L 0 -40 36 -90", 14f) } }; add("Four arrowheads out") { around(4) { fill("M 0 -98 L 34 -42 -34 -42 Z") } }; add("Three arrowheads round") { around(3) { fill("M -34 -84 L 42 -58 -26 -20 Z") } }
    solid("Two triangles", "M -90 -66 L 0 0 -90 66 Z M 4 -66 L 94 0 4 66 Z", 1.05f, 0.75f); solid("Bow tie", "M -94 -66 L 0 0 -94 66 Z M 94 -66 L 0 0 94 66 Z", 1.05f, 0.75f); solid("Stacked triangles", "M 0 -96 L 40 -38 -40 -38 Z M 0 -34 L 58 26 -58 26 Z M 0 30 L 78 94 -78 94 Z")
    add("Growing chevrons") { for (i in 0..3) { val h = 26f + 20f * i; val x = -72f + 42f * i; line("M ${x - h / 2.4f} ${-h} L $x 0 ${x - h / 2.4f} $h", 11f) } }; solid("Arrow in a circle", "O 0 0 97 M 66 0 L 6 -56 6 -20 -58 -20 -58 20 6 20 6 56 Z"); solid("Arrow in a square", "$square M 0 -64 L 58 0 20 0 20 62 -20 62 -20 0 -58 0 Z")
    add("Two turning arrows") { around(2) { line(arcOf(70f, -160f, 110f), 17f, round = false); fill("M ${px(-28f, 70f)} ${py(-28f, 70f)} L ${px(-54f, 102f)} ${py(-54f, 102f)} ${px(-54f, 38f)} ${py(-54f, 38f)} Z") } }; add("Three turning arrows") { around(3) { line(arcOf(74f, -150f, 62f), 15f, round = false); fill("M ${px(-62f, 74f)} ${py(-62f, 74f)} L ${px(-90f, 102f)} ${py(-90f, 102f)} ${px(-90f, 46f)} ${py(-90f, 46f)} Z") } }

    cat = "Line figures"
    for ((n, a, b) in listOf(Triple("Knot curve 2:3", 2f, 3f), Triple("Knot curve 3:4", 3f, 4f), Triple("Knot curve 1:3", 1f, 3f), Triple("Knot curve 3:5", 3f, 5f))) lined(n, closed(480) { t -> 91f * sin(a * t + if (a == 1f) TAU / 4f else 0.8f) to 91f * sin(b * t) }, if (a == 1f) 11f else 7f)
    /** A circle rolling in another one. */
    fun rolled(petals: Int, turns: Int, depth: Float) = closed(petals * 90) { t -> val s = t * turns; val k = petals.toFloat() / turns; val u = 92f / (1f + depth); (cos(s) + depth * cos(s * (k - 1f))) * u to (sin(s) - depth * sin(s * (k - 1f))) * u }
    lined("Rolled curve of five", rolled(5, 2, 0.4f), 7f); lined("Rolled curve of seven", rolled(7, 3, 0.45f), 6f); lined("Rolled curve of nine", rolled(9, 4, 0.35f), 5f); lined("Rolled curve of twelve", rolled(12, 5, 0.6f), 4.5f); lined("Rolled loops of six", rolled(6, 1, 0.45f), 7f)
    lined("String square", (0..8).joinToString(" ") { val q = -90f + 22.5f * it; "M $q -90 L 90 $q M 90 $q L ${-q} 90 M ${-q} 90 L -90 ${-q} M -90 ${-q} L $q -90" }, 3.6f); lined("String corner", (0..9).joinToString(" ") { val q = 19f * it; "M -88 ${-88 + q} L ${-88 + q} 88" } + " M -88 -88 L -88 88 88 88", 5f)
    lined("Joined pentagon", joined(5, 1, 92f) + " " + joined(5, 2, 92f), 7f); lined("Joined hexagon", joined(6, 1, 92f) + " " + joined(6, 2, 92f) + " " + joined(6, 3, 92f), 6f); lined("Joined octagon", (1..4).joinToString(" ") { joined(8, it, 92f) }, 4f)
    lined("Wire cube", ngon(6, 92f) + " " + spokes(6, 92f), 8f); lined("Wire box", "R -90 -50 50 90 R -50 -90 90 50 M -90 -50 L -50 -90 M 50 -50 L 90 -90 M 50 90 L 90 50 M -90 90 L -50 50", 8f); lined("Wire tetrahedron", ngon(3, 96f) + " M 0 -96 L 14 14 M 83 48 L 14 14 M -83 48 L 14 14", 8f); lined("Wire octahedron", "M 0 -94 L 88 6 0 94 -88 6 Z M -88 6 L -14 30 88 6 M 0 -94 L -14 30 0 94", 8f); lined("Wire pyramid", "M 6 -92 L 90 44 -10 88 -90 30 Z M 6 -92 L -10 88", 8f)
    lined("Three-loop knot", closed { t -> 31f * (sin(t) + 2f * sin(2f * t)) to 31f * (cos(t) - 2f * cos(2f * t)) }, 12f); lined("Four-loop knot", closed(480) { t -> val r = 58f + 32f * cos(4f / 3f * 3f * t); r * cos(3f * t) to r * sin(3f * t) }, 7f)
    lined("Square spiral", "M 0 0 L 22 0 22 22 -22 22 -22 -22 44 -22 44 44 -44 44 -44 -44 66 -44 66 66 -66 66 -66 -66 88 -66 88 88 -88 88 -88 -88", 10f, round = false); lined("Triangle spiral", "M" + (0..13).joinToString("") { val r = 8f + 7f * it; " ${px(-90f + 120f * it, r)} ${py(-90f + 120f * it, r)}" }, 8f); lined("Hexagon spiral", "M" + (0..23).joinToString("") { val r = 6f + 3.8f * it; " ${px(-90f + 60f * it, r)} ${py(-90f + 60f * it, r)}" }, 8f); lined("Web", (1..4).joinToString(" ") { ngon(8, 23f * it) } + " " + spokes(8, 94f), 5f)

    cat = "Tiles & grids"
    /** [f] at each place of [n] x [n]. */
    fun grid(n: Int, f: (Float, Float, Int, Int) -> String) = (0 until n * n).joinToString(" ") { k -> val s = 188f / n; f(-94f + s * (k % n + 0.5f), -94f + s * (k / n + 0.5f), k % n, k / n) }.trim().replace(Regex(" +"), " ")
    solid("Four squares", grid(2) { x, y, _, _ -> "R ${x - 32} ${y - 32} ${x + 32} ${y + 32}" }); solid("Sixteen squares", grid(4) { x, y, _, _ -> "R ${x - 17} ${y - 17} ${x + 17} ${y + 17}" }); solid("Four diamonds", (0..3).joinToString(" ") { ngon(4, 45f, 0f, px(90f * it, 50f), py(90f * it, 50f)) }); solid("Four dots", grid(2) { x, y, _, _ -> "O $x $y 38" })
    solid("Nine dots", grid(3) { x, y, _, _ -> "O $x $y 24" }); solid("Five dots", "O 0 0 26 O -66 -66 26 O 66 -66 26 O 66 66 26 O -66 66 26"); solid("Three dots", "O 0 -48 44 O 50 40 44 O -50 40 44"); solid("Ten dots", (0..3).joinToString(" ") { r -> (0..r).joinToString(" ") { "O ${(it - r / 2f) * 52f} ${-74f + r * 46f} 20" } }); solid("Seven dots", "O 0 0 27 " + (0..5).joinToString(" ") { "O ${px(60f * it, 66f)} ${py(60f * it, 66f)} 27" })
    solid("Three hexagons", (0..2).joinToString(" ") { ngon(6, 49f, -90f, px(-90f + 120f * it, 53f), py(-90f + 120f * it, 53f)) }); solid("Nine triangles", (0..2).joinToString(" ") { r -> (0..r).joinToString(" ") { ngon(3, 33f, -90f, (it - r / 2f) * 62f, -56f + r * 54f) } + if (r > 0) " " + (0 until r).joinToString(" ") { ngon(3, 14f, 90f, (it - (r - 1) / 2f) * 62f, -72f + r * 54f) } else "" })
    add("Checkered diamond") { inside(diamond) { fill(grid(6) { x, y, i, j -> if ((i + j) % 2 == 0) "R ${x - 15.7f} ${y - 15.7f} ${x + 15.7f} ${y + 15.7f}" else "" }) } }
    val stripes = (0..6).joinToString(" ") { "R -110 ${-100 + it * 30} 110 ${-84 + it * 30}" }
    add("Striped square") { inside(square) { fill(stripes) } }; add("Striped triangle") { inside(ngon(3, 104f)) { fill(stripes) } }; add("Striped hexagon") { inside(ngon(6, 97f)) { around(1, 90f) { fill(stripes) } } }
    add("Slant-striped square") { inside(square) { around(1, 45f) { fill((-5..5).joinToString(" ") { "R ${it * 26 - 7} -140 ${it * 26 + 7} 140" }) } } }; add("Netted square") { inside(square) { line((-4..4).joinToString(" ") { "M ${it * 45} -100 L ${it * 45 + 200} 100 M ${it * 45} -100 L ${it * 45 - 200} 100" }, 6f) }; line("R -90 -90 90 90", 8f) }
    solid("Halftone square", grid(6) { x, y, i, _ -> "O $x $y ${3f + 2.4f * i}" }); add("Fading squares") { for (i in 0..3) fill("R ${-94 + i * 48} -94 ${-52 + i * 48} 94", a = 1f - i * 0.24f) }; solid("Mosaic", "R -92 -92 24 24 R 34 -92 92 -34 R 34 -24 92 24 R -92 34 -44 92 R -34 34 24 92 R 34 34 92 92"); solid("Bricks", "R -92 -88 -4 -50 R 6 -88 92 -50 R -92 -40 -50 -2 R -40 -40 44 -2 R 54 -40 92 -2 R -92 8 -4 46 R 6 8 92 46 R -92 56 -50 92 R -40 56 44 92 R 54 56 92 92")
    solid("Plus of squares", "R -26 -26 26 26 R -26 -94 26 -36 R -26 36 26 94 R -94 -26 -36 26 R 36 -26 94 26"); add("Ring of squares") { around(8) { fill("R -17 -95 17 -61") } }; add("Ring of triangles") { around(8) { fill("M 0 -97 L 22 -58 -22 -58 Z") } }; add("Ring of diamonds") { around(6) { fill("M 0 -98 L 24 -62 0 -26 -24 -62 Z") } }

    check(out.size == 300) { "${out.size} geometric shapes: " + out.groupBy { it.cat }.map { "${it.key} ${it.value.size}" } }
    return out
}
