package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import com.subspace.stickerlab.anim.SoftField.TAU2
import com.subspace.stickerlab.anim.SoftField.ang
import com.subspace.stickerlab.anim.SoftField.cloud
import com.subspace.stickerlab.anim.SoftField.fr
import com.subspace.stickerlab.anim.SoftField.gl
import com.subspace.stickerlab.anim.SoftField.light
import com.subspace.stickerlab.anim.SoftField.noise
import com.subspace.stickerlab.anim.SoftField.sm
import com.subspace.stickerlab.anim.SoftField.threads
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Signs made of straight strokes, 10 wide and 16 high around the middle. */
private val RUNES = listOf(
    "M -3 8 L -3 -8 4 -3", "M -4 8 L -4 -8 4 -4 4 8", "M -3 8 L -3 -8 M -3 -4 L 4 0 -3 4", "M -3 8 L -3 -8 4 -4 M -3 -1 L 4 3", "M -3 8 L -3 -8 4 -4 -3 0 4 8", "M 4 -7 L -4 0 4 7", "M -4 -8 L 4 8 M 4 -8 L -4 8", "M -4 8 L -4 -8 M 4 8 L 4 -8 M -4 -3 L 4 3",
    "M 0 8 L 0 -8 M -4 -3 L 4 3", "M 0 -8 L 0 8", "M -4 -4 L 0 -8 4 -4 M 0 -8 L 0 8", "M 4 -8 L -3 -2 3 2 -4 8", "M -4 -8 L 0 -3 4 -8 M 0 -3 L 0 8", "M 0 -8 L 4 -3 0 2 -4 -3 Z M 0 2 L -4 8 M 0 2 L 4 8", "M -4 8 L -4 -8 4 0 M 4 8 L 4 -8 -4 0", "M 0 -8 L 4 0 0 8 -4 0 Z",
    "M -4 -8 L 4 -8 -4 8 4 8", "M 0 8 L 0 -8 M -4 -7 L 0 -3 4 -7", "M -4 8 L 0 -8 4 8 M -2 2 L 2 2", "M -4 -6 L 4 -6 M 0 -6 L 0 8 M -4 2 L 4 2",
)

/**
 * A hundred magic circles and a hundred shapes of rings for [ParticleShapes]: the same rules (never reorder or remove one).
 *
 * A circle is written as its layers from the outside in, with "|" between them; radii and widths in units, 100 = the radius, turns in degrees:
 * "o r w" ring, "d n r part w" ring of n dashes, "p n r w (turn)" polygon, "s n k r w (turn)" star of lines to every kth corner,
 * "D r" disc, "n n r q (turn)" n discs, "h n r q w (turn)" n small rings (what is under them goes), "t n r0 r1 w (turn)" strokes outward,
 * "u n r0 r1 q (turn)" n wedges q wide to a point, "r n r q (seed)" n runes, "v n r q (turn)" n triangles, "x n r q (turn)" n diamonds,
 * "m n r q (turn)" n crescents, "c n R r w (turn)" n circles of radius r around the middle, "a n r0 r1 q w (turn)" n petals, "w n r much w" waved ring,
 * "S n ro ri (turn)" filled star, "C r" crescent in the middle, "E r" eye, "k n r0 r1 bend w" n bent rays, "g r much" glow, "G r wide much" ring of light, "f r much" faint disc, "z r" clear up to r.
 */
internal fun circleParticleShapes(): List<ParticleShapes.Def> {
    val out = ArrayList<ParticleShapes.Def>()
    var cat = ""
    fun x(a: Float, r: Float) = cos(a / 360f * TAU2) * r
    fun y(a: Float, r: Float) = sin(a / 360f * TAU2) * r
    fun ShapePen.erase(f: ShapePen.() -> Unit) { p.blendMode = BlendMode.DST_OUT; f(); p.blendMode = null }
    fun ShapePen.moon(r: Float) = fill("O 0 0 $r", path("O ${r * 0.46f} 0 ${r * 0.8f}"))
    fun ShapePen.layer(d: String) {
        val t = d.trim().split(' '); val v = FloatArray(7) { t.getOrNull(it + 1)?.toFloat() ?: 0f }; val n = v[0].toInt()
        when (t[0]) {
            "o" -> line("O 0 0 ${v[0]}", v[1])
            "d" -> { val s = 360f / n; val q = StringBuilder(); for (i in 0 until n) { q.append(" M"); val m = max(3, (s * v[2] / 5f).toInt()); for (j in 0..m) { val a = -90f + s * (i - v[2] / 2f + v[2] * j / m); q.append(" ${x(a, v[1])} ${y(a, v[1])}") } }; line(q.toString(), v[3], round = false) }
            "p" -> line(ngon(n, v[1], -90f + v[3]), v[2])
            "s" -> {
                val k = v[1].toInt(); val q = StringBuilder(); val done = BooleanArray(n)
                for (b in 0 until n) if (!done[b]) { q.append(" M"); var i = b; do { done[i] = true; q.append(" ${x(-90f + v[4] + 360f * i / n, v[2])} ${y(-90f + v[4] + 360f * i / n, v[2])}"); i = (i + k) % n } while (i != b); q.append(" Z") }
                line(q.toString(), v[3])
            }
            "D" -> fill("O 0 0 ${v[0]}")
            "n" -> around(n, v[3]) { fill("O 0 ${-v[1]} ${v[2]}") }
            "h" -> { erase { around(n, v[4]) { fill("O 0 ${-v[1]} ${v[2]}") } }; around(n, v[4]) { line("O 0 ${-v[1]} ${v[2]}", v[3]) } }
            "t" -> around(n, v[4]) { line("M 0 ${-v[1]} L 0 ${-v[2]}", v[3], round = false) }
            "u" -> around(n, v[4]) { fill("M ${-v[3]} ${-v[1]} L 0 ${-v[2]} ${v[3]} ${-v[1]} Z") }
            "r" -> around(n) { i -> at(0f, -v[1], v[2] / 8f) { line(RUNES[(i * 7 + (v[3] * 3).toInt()) % RUNES.size], max(18f / v[2], 1f)) } }
            "v" -> around(n, v[3]) { fill(ngon(3, v[2], -90f, 0f, -v[1])) }
            "x" -> around(n, v[3]) { fill("M 0 ${-v[1] - v[2] * 1.4f} L ${v[2] * 0.8f} ${-v[1]} 0 ${-v[1] + v[2] * 1.4f} ${-v[2] * 0.8f} ${-v[1]} Z") }
            "m" -> around(n, v[3]) { at(0f, -v[1], 1f, 90f) { moon(v[2]) } }
            "c" -> around(n, v[4]) { line("O 0 ${-v[1]} ${v[2]}", v[3]) }
            "a" -> around(n, v[5]) { val m = (v[1] + v[2]) / 2f; line("M 0 ${-v[1]} Q ${v[3] * 2f} ${-m} 0 ${-v[2]} Q ${-v[3] * 2f} ${-m} 0 ${-v[1]} Z", v[4]) }
            "w" -> line(curve(360) { f -> val r = v[1] + v[2] * cos(TAU2 * f * n); sin(TAU2 * f) * r to -cos(TAU2 * f) * r } + " Z", v[3])
            "S" -> fill(nstar(n, v[1], v[2], -90f + v[3]))
            "C" -> at(v[0] * 0.12f, 0f) { moon(v[0]) }
            "E" -> { val r = v[0]; line("M ${-r} 0 Q 0 ${-1.25f * r} $r 0 Q 0 ${1.25f * r} ${-r} 0 Z", 3f); fill("O 0 0 ${r * 0.38f} O 0 0 ${r * 0.16f}") }
            "k" -> around(n) { line("M 0 ${-v[1]} Q ${v[3]} ${-(v[1] + v[2]) / 2f} 0 ${-v[2]}", v[4]) }
            "g" -> glow(0f, 0f, v[0], v[1])
            "G" -> { val r = v[0]; val w = v[1]; for (i in 0 until 5) line("O 0 0 $r", w * (1f - i * 0.19f), v[2] * 0.3f) }
            "f" -> fill("O 0 0 ${v[0]}", a = v[1])
            "z" -> erase { fill("O 0 0 ${v[0]}") }
            else -> error(d)
        }
    }
    fun seal(name: String, layers: String) { out += ParticleShapes.Def(name, cat, 1.05f, 1.05f) { c, p, r -> ShapePen(c, p, r).run { for (l in layers.split('|')) layer(l) } } }
    fun soft(name: String, f: (Float, Float) -> Float) { out += softShape(name, cat, f) }

    cat = "Star circles"
    seal("Hexagram circle", "o 96 3.4|o 89 1.8|s 6 2 89 2.8|o 45 2.4|s 6 2 45 2|D 6")
    seal("Pentagram circle", "o 96 3.4|o 86 2|s 5 2 86 3|o 32 2|n 5 32 4.5 36|D 7")
    seal("Heptagram circle", "o 96 3|o 80 2|s 7 3 80 2.6|n 7 88 4|o 22 2.4|D 9")
    seal("Octagram circle", "o 96 3|s 8 3 94 2.4|o 38 2.4|o 30 1.8|S 8 26 11")
    seal("Enneagram circle", "o 96 3.4|d 36 88 0.5 4|s 9 4 82 2.2|o 82 2|D 10")
    seal("Two squares circle", "o 96 3|s 8 2 94 2.8|o 66 2.4|p 4 62 2.4|p 4 43 2.4 45|o 29 2.2|D 8")
    seal("Three triangles circle", "o 96 3|s 9 3 94 2.4|o 47 2.4|s 9 3 45 2|D 12")
    seal("Four triangles circle", "o 96 3|o 90 1.8|s 12 4 90 2|o 44 3|n 12 36 3.4|o 27 2|D 7")
    seal("Twelve-point weave circle", "o 96 3|s 12 5 94 1.8|o 24 2.6|D 11")
    seal("Star with five orbs", "o 80 3|s 5 2 80 2.8|h 5 80 15 2.8|n 5 80 5|o 30 2.2|D 6")
    seal("Star with six orbs", "o 80 3|o 73 1.8|s 6 2 80 2.6|h 6 80 14 2.8|S 6 26 12|o 34 2")
    seal("Triangle with three orbs", "o 74 3|p 3 74 3|h 3 74 21 3|n 3 74 9|o 36 2.4|p 3 34 2.2 60|D 7")
    seal("Square with four orbs", "o 76 3|p 4 76 2.8|p 4 54 2.2 45|h 4 76 18 2.8|S 4 74 0|x 4 76 6|o 36 2.2|D 9")
    seal("Star inside a star", "o 96 3.4|s 5 2 94 2.6|s 5 2 36 2.2 180|o 36 2|D 5")
    seal("Hexagram in a hexagon", "p 6 96 3|p 6 87 1.8|o 74 2.4|s 6 2 74 2.6|p 6 41 2 30|D 9")
    seal("Hexagram with gems", "o 96 3|o 71 2.4|s 6 2 71 2.6|x 6 83 7|x 6 83 4 30|o 38 2|x 1 0 15")
    seal("Star of long rays", "o 62 2.6|o 56 1.6|u 8 62 98 7|u 8 62 80 5 22.5|s 8 3 56 2.2|D 9")
    seal("Star over a wheel", "o 96 3|o 60 2.2|t 24 60 96 1.8|S 6 58 30|z 19|o 19 2.4|D 7")
    seal("Star with bent rays", "o 96 3|k 12 32 94 22 2.4|o 32 2.8|s 5 2 30 2.2")
    seal("Star in a waved ring", "w 12 90 5 2.8|o 78 2|s 7 2 78 2.4|o 48 2|S 7 40 20|z 9")
    seal("Compass circle", "o 96 3|o 76 2|t 72 76 83 1.6|t 8 76 92 3|S 4 74 13|S 4 46 12 45|z 7|o 7 2.4")
    seal("Knotted star circle", "o 96 2.8|c 6 47 47 2.2|s 6 2 94 2.2|D 8")
    seal("Star gate", "o 96 5|o 82 2|v 7 89 5|v 7 74 6 180|d 28 66 0.6 5|s 7 3 58 1.8|D 5")
    seal("Pentagon circle", "o 96 3|p 5 94 2.8|p 5 76 2.4 36|p 5 61 2.2|p 5 49 2 36|p 5 39 2|D 10")
    seal("Fine star circle", "o 96 2|o 92 2|s 16 7 92 1.4|o 18 2|D 8")

    cat = "Rune circles"
    seal("Ring of runes", "o 96 3.4|o 72 2.6|r 16 84 8")
    seal("Two rings of runes", "o 97 2.8|o 77 2|r 20 87 6.8|o 54 2|r 12 65.5 7.5 4|D 6")
    seal("Runes and a hexagram", "o 96 3|o 74 2.4|r 18 85 7.5 2|s 6 2 74 2.4|o 37 2|D 8")
    seal("Runes and a pentagram", "o 96 3|o 74 2.4|r 15 85 7.8 5|s 5 2 74 2.6|h 1 0 14 2.4|D 5")
    seal("Runes and an octagram", "o 96 3|o 75 2.2|r 24 85.5 6.5 1|s 8 3 75 2.2|o 28 2.4|n 8 20 3|D 6")
    seal("Runes and three moons", "o 96 3|o 74 2.4|r 18 85 7.4 7|p 3 72 2.4|m 3 48 11 60|D 9")
    seal("Runes and an eye", "o 96 3|o 74 2.4|r 18 85 7.4 3|p 3 73 2.6|E 26")
    seal("Runes and a sun", "o 96 3|o 74 2.2|r 16 85 7.6 6|u 16 36 70 6|o 32 2.8|D 20")
    seal("Runes and a crescent", "o 96 3|o 74 2.4|r 14 85 8 8|C 46|S 5 17 7")
    seal("Runes in circles", "o 82 2.8|h 8 82 15 2.6|r 8 82 8 3|o 56 2|s 8 3 56 2|D 7")
    seal("Six runes in circles", "o 76 2.6|o 70 1.6|h 6 76 20 2.8|r 6 76 11.5 5|s 6 2 52 2.4|o 26 2|D 8")
    seal("One big rune", "o 96 3.4|o 88 1.8|d 24 79 0.4 7|o 70 2|r 1 0 40 13")
    seal("One rune in a star", "o 96 3|s 6 2 94 2.6|h 1 0 40 2.6|r 1 0 26 4")
    seal("Three runes in a triangle", "o 96 3|o 90 1.6|p 3 90 2.6|p 3 45 2.4 60|r 3 60 13 2|n 3 25 0|D 7")
    seal("Four runes and a cross", "o 96 3|o 78 2|t 4 0 78 2.6 45|r 4 48 17 3|h 1 0 15 2.6|D 5|n 24 87 2.4")
    seal("Runes between rays", "o 96 3|t 12 40 96 2 15|r 12 74 10 9|o 40 2.6|o 32 1.8|D 14")
    seal("Runes on a square seal", "p 4 97 3|p 4 97 3 45|h 1 0 62 2.6|o 44 2.2|r 12 53 6.6 2|s 4 1 42 2.2|D 9")
    seal("Broken rune ring", "d 6 96 0.8 3.4|d 6 74 0.8 2.6|r 18 85 7.5 11|x 6 85 6 30|d 3 60 0.7 2.6|d 3 50 0.7 2.6 |D 10")
    seal("Bare runes", "r 14 86 10 5|r 8 50 10 1|D 10")
    seal("Bare runes and a star", "r 12 84 11 8|s 5 2 62 3|o 62 2.8")
    seal("Rune clock", "o 96 3|o 72 2|r 12 84 8.5 0|t 60 66 71 1.5|S 4 60 7|z 5|o 5 2.4")
    seal("Rune wheel", "o 96 4|o 68 2.6|t 12 68 96 2.4 15|r 12 82 8.5 6|o 22 3|t 12 22 68 1.8|D 10")
    seal("Rune spiral", "o 96 2.6|r 22 87 6.4 1|r 15 69 6.4 4|r 9 51 6.4 8|r 5 33 6.4 2|D 8")
    seal("Dense rune seal", "o 97 2.6|o 83 1.8|r 30 90 4.6 1|o 81 1.8|s 9 2 81 1.8|r 9 52 6.5 5|o 40 2|s 9 4 40 1.6|D 5")
    seal("Shield of runes", "o 96 3|p 6 94 2.4|r 6 70 13 7|p 6 52 2.4|p 6 44 1.8|S 6 36 18")

    cat = "Moon & sun circles"
    seal("Moon circle", "o 96 3|o 88 1.8|C 62|n 7 78 2.4|S 5 15 6")
    seal("Eight moons circle", "o 96 3|o 64 2.4|m 8 81 10|o 40 2|D 24")
    seal("Phases of the moon", "o 96 2.8|o 60 2.4|h 8 78 11 2.2|n 1 78 11|m 2 78 10 -45|m 2 78 10 45|S 8 50 20|D 8")
    seal("Three crescents", "o 96 3|m 3 56 27|o 22 2.4|D 10|n 3 80 4 60")
    seal("Crescents back to back", "o 96 2.6|m 4 70 17|m 4 40 11 45|D 9")
    seal("Sun circle", "o 96 2.6|u 16 52 92 7|o 48 3|D 34")
    seal("Sun with bent rays", "o 96 2.8|k 16 42 92 14 3|o 42 3|o 34 1.8|D 22")
    seal("Sun with an eye", "u 12 66 98 9|u 12 66 84 5 15|o 64 3|o 56 1.8|E 40")
    seal("Sun with petals", "o 96 2.8|a 12 40 92 9 2.4|o 38 2.6|S 12 30 18|z 7")
    seal("Double sun circle", "u 24 80 98 6|o 78 2.6|u 12 38 72 6|o 36 2.6|D 14")
    seal("Sun and moon", "o 96 3|o 60 2.4|u 24 60 90 4|C 42|D 0")
    seal("Eclipse seal", "o 96 2.4|u 32 64 90 3|f 62 0.35|o 62 3|D 44|z 38")
    seal("Star and crescent circle", "o 96 3|d 12 86 0.6 5|C 60|s 5 2 20 2.4|n 12 74 2")
    seal("Starry sky circle", "o 96 3|o 88 1.6|S 4 84 8|S 4 52 7 45|n 8 68 3 22.5|n 8 40 2 0|D 9")
    seal("Ring of stars seal", "o 97 2.6|o 71 2.2|s 5 2 71 2.2|n 5 84 3 36|v 5 84 8|v 5 84 8 180|D 11")
    seal("Orbit circle", "o 95 2|o 70 2|o 45 2|n 1 95 5 40|n 1 70 7 190|n 1 45 5 290|n 1 70 4 20|D 16")
    seal("Planet table", "o 90 2.2|o 68 2.2|o 46 2.2|h 3 90 8 2.4|n 3 68 6 40|h 4 46 6 2.2 20|u 8 14 32 4|D 12")
    seal("Star map", "o 96 3|t 12 30 96 1.4|o 74 1.4|o 52 1.4|o 30 1.6|n 5 63 4 11|n 7 85 3 31|n 3 41 4 50|S 4 24 7")
    seal("Zodiac wheel", "o 97 3|o 71 2.4|t 12 71 97 2 15|x 4 84 6|n 4 84 5 30|v 4 84 7 60|o 52 1.8|s 12 5 52 1.5|D 6")
    seal("Hourglass circle", "o 96 3|o 86 1.8|u 2 74 0 42|h 4 74 5 2 45|h 1 0 7 2.4|t 60 86 95 1.5")
    seal("Flame circle", "o 60 2.6|k 14 60 96 16 3|k 14 60 90 -8 2|s 3 1 58 2.6|s 3 1 58 2.6 60|D 9")
    seal("Drop circle", "o 96 2.8|a 8 52 90 12 2.6|n 8 74 3.4|o 48 2.4|w 8 36 6 2.4|D 14")
    seal("Leaf circle", "o 96 2.8|a 6 12 92 17 2.6|t 6 12 80 1.6|n 6 80 5 30|D 9")
    seal("Snow circle", "o 96 2.6|t 6 0 90 3|v 6 74 8|t 6 40 62 2.4 30|p 6 40 2.4|p 6 62 2 30|D 8")
    seal("Eye circle", "o 96 3|o 90 1.6|p 3 88 2.4|p 3 88 2.4 60|z 47|o 47 2.6|E 41")

    cat = "Glowing seals"
    seal("Glowing hexagram", "G 92 16 0.8|o 92 3|s 6 2 90 3|g 60 0.6|D 6")
    seal("Glowing pentagram", "G 90 18 0.8|o 90 3|s 5 2 90 3.2|g 34 0.9")
    seal("Glowing rune ring", "f 96 0.14|G 96 8 0.7|o 74 2.4|r 16 85 7.8 2|g 70 0.6")
    seal("Glowing portal", "G 84 30 0.9|o 96 2.4|o 72 2.6|g 70 0.5|k 24 22 70 30 1.4")
    seal("Glowing well", "f 96 0.2|o 96 3|f 72 0.25|o 72 2.6|f 48 0.35|o 48 2.4|f 24 0.9")
    seal("Light through a star", "f 96 0.22|o 96 3|S 6 92 53|z 40|g 40 1|o 40 2.4")
    seal("Filled star seal", "D 96|z 90|S 5 90 34.4|z 22|o 22 0|D 12")
    seal("Dark rune seal", "D 97|z 90|f 88 0.85|o 88 1|z 58|o 52 2.6|s 6 2 52 2.4|n 6 80 0|D 8")
    seal("Seal with a burning edge", "u 48 84 98 4|G 84 12 0.8|o 84 3|s 7 2 82 2.4|g 44 0.8")
    seal("Seal with light rays", "g 98 0.5|t 24 60 98 1.6|t 24 60 86 2.6 7.5|o 58 3|s 8 3 56 2.2|D 12")
    seal("Sealing cross", "o 96 3|t 4 0 94 14|z 26|o 26 3|D 14|h 4 94 0 0|f 90 0.18|o 76 2")
    seal("Summoning circle", "o 97 3|o 91 1.6|o 72 2|r 21 81.5 6.2 9|s 7 3 72 1.8|h 7 72 8 2.2|g 40 0.8|C 18")
    seal("Healing circle", "G 94 12 0.7|o 94 2.8|a 8 34 88 13 2.4|t 4 0 24 12|o 32 2.4|f 90 0.12")
    seal("Shielding circle", "f 96 0.16|o 96 5|p 6 90 2.6|p 6 60 2.4 30|o 52 2.2|p 3 50 2.4|p 3 25 0 60|g 30 0.9")
    seal("Teleport circle", "G 80 26 0.7|d 3 96 0.7 5|d 3 82 0.7 3 |d 6 66 0.6 5|d 12 50 0.5 5|o 34 2.4|g 32 1")
    seal("Binding circle", "o 96 3|c 12 80 15 2|o 64 2.4|s 6 2 64 2.4|c 6 32 32 1.8|D 7")
    seal("Storm circle", "o 96 3|k 9 20 92 40 2.6|k 9 20 92 -40 1.4|g 40 0.9|D 10")
    seal("Water circle", "o 96 3|w 16 84 4 2.4|w 12 70 5 2.4|w 8 54 6 2.4|w 6 34 6 2.4|D 14")
    seal("Fire circle", "o 96 3|p 3 94 3|u 9 40 72 8|o 40 2.4|g 38 1")
    seal("Earth circle", "o 96 3|p 3 94 3 180|p 4 44 2.6 45|p 4 30 2.4|t 3 64 94 2.4|D 10")
    seal("Wind circle seal", "o 96 3|k 5 14 90 52 3|k 5 14 90 36 2|D 11|n 5 80 4 36")
    seal("Clockwork circle", "d 24 94 0.55 9|o 86 2.6|o 60 2.2|t 8 60 86 3|d 12 52 0.5 8|o 44 2.4|s 8 3 42 1.8|D 8")
    seal("Alchemy circle", "o 96 3|p 4 94 2.4 45|p 3 92 2.4|o 46 2.6|p 4 46 2|h 1 0 18 2.4|D 6|n 3 78 0")
    seal("Overlapping seals", "c 3 38 56 2.4|c 3 38 47 1.6|o 96 2.6|n 3 72 5 60|D 9")
    seal("Double-walled seal", "D 97|z 86|d 40 91.5 0.45 0|n 20 91 0|o 78 2|D 74|z 64|s 6 2 64 2.6|D 14|n 40 91.5 2.6")

    cat = "Ring patterns"
    seal("Ring of long dashes", "d 8 88 0.7 10"); seal("Ring of short dashes", "d 24 88 0.5 12"); seal("Ring of hair dashes", "d 48 86 0.35 18"); seal("Two dashed rings in turn", "d 12 90 0.5 9|t 12 52 72 11 15"); seal("Three dashed rings", "d 18 92 0.6 7|d 12 70 0.6 7|d 8 48 0.6 7")
    seal("Ring of capsules", "t 14 70 90 10|n 14 90 5|n 14 70 5"); seal("Ring of triangles outward", "v 12 82 13"); seal("Ring of triangles inward", "v 12 80 13 180|o 96 2.4"); seal("Ring of gems", "x 16 82 9"); seal("Ring of crescents", "m 10 78 15")
    seal("Ring of small rings", "c 14 82 14 3.4"); seal("Ring of linked circles", "c 12 74 22 3"); seal("Rosette of rings", "c 8 48 48 2.4"); seal("Fine rosette of rings", "c 18 48 47 1.4"); seal("Open rosette of rings", "c 16 62 34 1.8")
    seal("Ring of petals", "a 12 50 96 11 3"); seal("Ring of filled rays", "u 20 60 98 8"); seal("Ring of inward rays", "u 20 96 56 9|o 96 2.6"); seal("Ring of rays both ways", "o 74 4|u 18 74 98 7|u 18 74 50 7"); seal("Ring of bent rays", "k 20 52 96 18 4")
    seal("Fine waved ring", "w 24 88 7 3.4"); seal("Three waved rings", "w 10 88 7 3.4|w 10 68 7 3.4|w 10 48 7 3.4"); seal("Woven ring", "w 9 82 12 4|c 1 0 0 0|w -9 82 -12 4"); seal("Ring of strokes", "t 40 70 96 3"); seal("Ring of long and short strokes", "t 12 60 96 4|t 12 74 96 3 15|t 24 84 96 2 7.5")

    cat = "Ring sets"
    seal("Four even rings", "o 92 6|o 70 6|o 48 6|o 26 6"); seal("Seven fine rings", "o 95 2.4|o 82 2.4|o 69 2.4|o 56 2.4|o 43 2.4|o 30 2.4|o 17 2.4"); seal("Rings thinning inward", "o 86 18|o 62 11|o 44 7|o 31 4|o 22 2.4"); seal("Rings thinning outward", "o 95 2.4|o 85 4|o 72 7|o 54 12|D 34"); seal("Rings closing up", "o 94 4|o 84 4|o 72 4|o 56 4|o 34 4")
    seal("Ring in a thick ring", "o 78 34|o 48 3"); seal("Thick ring with a groove", "o 88 14|o 66 14"); seal("Ring with a disc", "o 88 10|D 52"); seal("Ring with a small disc", "o 90 5|D 18"); seal("Dashed and plain rings", "o 94 4|d 20 80 0.5 9|o 66 4|d 14 52 0.5 9|o 38 4")
    seal("Ring with four gates", "d 4 90 0.72 7|d 4 72 0.72 7|n 4 81 6 45"); seal("Ring with orbs", "o 80 5|n 6 80 13"); seal("Ring with open orbs", "o 80 4|h 6 80 14 4"); seal("Two rings with orbs between", "o 95 4|o 61 4|n 12 78 9"); seal("Two rings with gems between", "o 95 4|o 57 4|x 12 76 9")
    seal("Two rings with spokes", "o 94 4|o 56 4|t 20 56 94 3"); seal("Two rings with a zigzag", "o 95 3.6|o 60 3.6|s 18 1 78 0|v 18 72 9|v 18 85 6 10"); seal("Two rings with triangles", "o 95 4|o 58 4|v 12 75 13"); seal("Two rings with circles", "o 95 3.4|o 57 3.4|c 10 76 17 3"); seal("Ring with thorns", "o 72 7|u 14 74 98 6")
    seal("Ring with a cross", "o 90 7|t 4 0 90 7"); seal("Ring with a triangle", "o 92 6|p 3 90 6"); seal("Ring with a square", "o 92 6|p 4 90 6 45"); seal("Ring with a hexagon", "o 92 5|p 6 90 5|o 76 4"); seal("Ring with crossing lines", "o 92 5|s 10 4 90 2.6")

    fun l(x: Float, y: Float) = hypot(x, y)
    fun turn(x: Float, y: Float) = fr(ang(x, y) / TAU2 + 0.25f)
    cat = "Soft rings"
    soft("Glowing thin ring") { x, y -> light(l(x, y) - 0.7f, 0.05f) * sm(1.03f, 0.8f, l(x, y)) }; soft("Glowing broad ring") { x, y -> gl(l(x, y) - 0.62f, 0.24f) }; soft("Ring glowing inward") { x, y -> val q = l(x, y); sm(0.95f, 0.91f, q) * exp(-(0.92f - q).coerceAtLeast(0f) / 0.25f) }; soft("Ring glowing outward") { x, y -> val q = l(x, y); sm(0.5f, 0.54f, q) * exp(-(q - 0.54f).coerceAtLeast(0f) / 0.17f) * sm(1.03f, 0.8f, q) }; soft("Two glowing rings") { x, y -> val q = l(x, y); (light(q - 0.74f, 0.045f) + 0.8f * light(q - 0.42f, 0.04f)) * sm(1.03f, 0.8f, q) }
    soft("Four glowing rings") { x, y -> val q = l(x, y); var m = 0f; for (k in 0..3) m += (1f - 0.2f * k) * gl(q - 0.22f - 0.22f * k, 0.045f); m }; soft("Ring fading around") { x, y -> gl(l(x, y) - 0.78f, 0.11f) * turn(x, y) * sm(1f, 0.985f, turn(x, y)) }; soft("Ring fading both ways round") { x, y -> gl(l(x, y) - 0.76f, 0.12f) * (0.5f + 0.5f * cos(ang(x, y) * 2f)).pow(1.3f) }; soft("Three fading arcs") { x, y -> gl(l(x, y) - 0.78f, 0.1f) * fr(turn(x, y) * 3f).pow(1.4f) * sm(1f, 0.95f, fr(turn(x, y) * 3f)) }; soft("Nested fading arcs") { x, y -> val q = l(x, y); var m = 0f; for (k in 0..3) { val t = fr(turn(x, y) + k * 0.27f); m += gl(q - 0.88f + 0.2f * k, 0.06f) * t * t * sm(1f, 0.97f, t) }; m }
    soft("Ring lit from above") { x, y -> gl(l(x, y) - 0.76f, 0.1f) * (0.12f + 0.88f * sm(0.7f, -0.8f, y)) }; soft("Ring thick to thin") { x, y -> gl(l(x, y) - 0.72f, 0.04f + 0.12f * (0.5f + 0.5f * sin(ang(x, y)))) }; soft("Ring of soft spots") { x, y -> val a = (turn(x, y) * 12f); val u = (fr(a) - 0.5f) * TAU2 * 0.74f / 12f; gl(hypot(u, l(x, y) - 0.74f), 0.12f) }; soft("Ring of soft beams") { x, y -> val q = l(x, y); (0.5f + 0.5f * cos(ang(x, y) * 20f)).pow(2) * sm(0.35f, 0.6f, q) * sm(1f, 0.55f, q) * 1.2f }; soft("Ring with a light running round") { x, y -> val q = l(x, y); val t = min(turn(x, y), 1f - turn(x, y)); 0.35f * gl(q - 0.74f, 0.05f) + gl(q - 0.74f, 0.13f) * exp(-t / 0.05f) }
    soft("Ring with bright knots") { x, y -> val q = l(x, y); val u = (0.5f + 0.5f * cos(ang(x, y) * 5f + 1.57f)).pow(6); gl(q - 0.72f, 0.05f + 0.1f * u) * (0.4f + 0.6f * u) }; soft("Oval rings of light") { x, y -> var m = 0f; for (k in 0..2) { val t = k * 1.0472f; val u = x * cos(t) + y * sin(t); val v = -x * sin(t) + y * cos(t); m += 0.75f * gl(l(u, v * 2.6f) - 0.84f, 0.07f) }; m }; soft("Flat ring of light") { x, y -> val q = l(x, y * 3f); gl(q - 0.8f, 0.12f) * (0.5f + 0.5f * sm(-0.3f, 0.3f, y)) }; soft("Rings spreading to one side") { x, y -> var m = 0f; for (k in 0..4) { val r = 0.18f + 0.17f * k; m += (1f - 0.16f * k) * gl(l(x, y - 0.8f + r) - r, 0.035f) }; m }; soft("Rings pulled apart") { x, y -> var m = 0f; for (k in -2..2) m += (1f - 0.22f * abs(k)) * gl(l(x - 0.13f * k, y) - 0.66f, 0.035f); m }
    soft("Ring with an inner shade") { x, y -> val q = l(x, y); sm(0.95f, 0.92f, q) * (0.12f + 0.5f * sm(0.2f, 0.8f, q) * (0.5f + 0.5f * (x + y) / 1.4f) + gl(q - 0.89f, 0.03f)) }; soft("Ring in fine grooves") { x, y -> val q = l(x, y); sm(0.95f, 0.92f, q) * sm(0.4f, 0.43f, q) * (0.35f + 0.65f * (0.5f + 0.5f * cos(q * 90f))) * (0.45f + 0.55f * abs(cos(ang(x, y) - 0.8f))) }; soft("Ring in steps of light") { x, y -> val q = l(x, y); if (q > 0.96f || q < 0.16f) 0f else (floor((q - 0.16f) / 0.16f) + 1f) / 5f * sm(0.96f, 0.93f, q) }; soft("Ring with a soft shadow") { x, y -> max(sm(0.05f, 0.03f, abs(l(x + 0.05f, y + 0.07f) - 0.68f) - 0.07f), 0.4f * gl(l(x - 0.07f, y - 0.1f) - 0.68f, 0.14f)) }; soft("Turned ribbon ring") { x, y -> val a = ang(x, y); val w = 0.16f * abs(cos(a * 2f)) + 0.012f; val d = (l(x, y) - 0.74f) / w; sm(1.1f, 0.85f, abs(d)) * (if (cos(a * 2f) > 0f) 0.6f - 0.35f * d else 0.4f + 0.25f * d).coerceAtLeast(0.1f) }

    cat = "Living rings"
    fun around(x: Float, y: Float, n: Int, r: Float, seed: Float) = noise(turn(x, y) * n, r + seed, n)
    soft("Burning ring") { x, y -> val q = l(x, y); val h = 0.3f * around(x, y, 26, 0f, 3f) + 0.14f * around(x, y, 60, 0f, 8f); sm(0.5f, 0.56f, q) * sm(0.62f + h, 0.5f + 0.4f * h, q) }; soft("Ring of flames") { x, y -> val q = l(x, y); val t = turn(x, y); val n = cloud(t * 12f + 0f, q * 3.2f, 12); sm(0.42f, 0.5f, q) * sm(0.15f, 0.6f, n * 1.3f - (q - 0.5f) * 1.5f) }; soft("Ring of lightning") { x, y -> val q = l(x, y); val d = q - 0.72f - 0.22f * (cloud(turn(x, y) * 14f, 3f, 14) - 0.5f); light(d, 0.028f) * sm(1.03f, 0.85f, q) }; soft("Three rings of lightning") { x, y -> val q = l(x, y); var m = 0f; for (k in 0..2) m += (1f - 0.25f * k) * light(q - 0.7f - 0.34f * (cloud(turn(x, y) * 11f, 5f + 7f * k, 11) - 0.5f), 0.018f); m * sm(1.03f, 0.85f, q) }; soft("Ring of torn mist") { x, y -> val q = l(x, y); gl(q - 0.68f, 0.24f) * sm(0.42f, 0.62f, cloud(turn(x, y) * 9f, q * 4f + 2f, 9)) }
    soft("Ring of ink") { x, y -> val q = l(x, y); val e = 0.13f * (around(x, y, 9, 0f, 4f) - 0.5f); val w = 0.06f + 0.14f * around(x, y, 7, 0f, 9f); sm(w + 0.015f, w - 0.015f, abs(q - 0.72f + e)) * (0.72f + 0.28f * around(x, y, 30, q * 14f, 2f)) }; soft("Brushed ring") { x, y -> val q = l(x, y); val t = turn(x, y); val h = noise(q * 30f, 4f); sm(0.95f, 0.92f, q) * sm(0.58f, 0.61f, q) * sm(0.62f + 0.38f * h, 0.45f + 0.4f * h, t) * (0.4f + 0.6f * noise(q * 34f, 9f)) * sm(0f, 0.02f, t) }; soft("Dry-brushed ring") { x, y -> val q = l(x, y); val t = turn(x, y); sm(0.96f, 0.9f, q) * sm(0.56f, 0.62f, q) * sm(0.3f, 0.5f, noise(q * 32f, 7f) + 0.4f * noise(t * 16f, q * 26f, 16) - 0.55f * t + 0.12f) }; soft("Chalk ring") { x, y -> val q = l(x, y); sm(0.11f, 0.05f, abs(q - 0.76f + 0.05f * (around(x, y, 11, 0f, 6f) - 0.5f))) * sm(0.32f, 0.6f, noise(x * 40f + 60f, y * 40f + 60f)) }; soft("Sprayed ring") { x, y -> val q = l(x, y); sm(0f, 0.25f, gl(q - 0.68f, 0.2f) - 0.85f * noise(x * 38f + 70f, y * 38f + 70f)) }
    soft("Ring of star dust") { x, y -> val q = l(x, y); 0.35f * gl(q - 0.7f, 0.13f) + gl(q - 0.7f, 0.24f) * noise(x * 28f + 40f, y * 28f + 40f).pow(6) * 2.4f }; soft("Ring of bubbles") { x, y -> var m = 0f; for (i in 0 until 22) { val a = TAU2 * i / 22f; val f = fr(sin(i * 12.9898f) * 43758.547f); val r = 0.72f + 0.16f * (fr(i * 0.618f) - 0.5f); val d = l(x - cos(a) * r, y - sin(a) * r) / (0.07f + 0.1f * f); if (d < 1f) m = max(m, sm(1f, 0.88f, d) * (0.15f + 0.85f * d.pow(3))) }; m }; soft("Ring of drops") { x, y -> val q = l(x, y); val t = turn(x, y) * 14f; val i = floor(t).toInt(); val f = fr(sin(i * 7.3f + 1f) * 4375.8f); val u = (fr(t) - 0.5f) * TAU2 * q / 14f; val s = q - 0.66f - 0.2f * f; max(gl(u, 0.09f * sm(-0.35f, 0.05f, s)) * sm(0.1f, 0.04f, s) * sm(-0.3f, 0f, s), 0f) }; soft("Splashed ring") { x, y -> val q = l(x, y); val h = around(x, y, 24, 0f, 5f).pow(2.5f) * 0.4f; sm(0.5f, 0.54f, q) * sm(0.64f + h, 0.6f + h, q) + 0.9f * sm(0.05f, 0.025f, abs(q - 0.84f - 0.1f * around(x, y, 24, 0f, 5f))) * sm(0.72f, 0.8f, around(x, y, 24, 0f, 5f)) }; soft("Frozen ring") { x, y -> val q = l(x, y); val h = around(x, y, 34, 0f, 12f); sm(0.6f, 0.64f, q) * sm(0.68f + 0.3f * h, 0.6f + 0.3f * h, q) * (0.4f + 0.6f * around(x, y, 34, 0f, 30f)) + 0.6f * gl(q - 0.63f, 0.03f) }
    soft("Ring of roots") { x, y -> val q = l(x, y); gl(q - 0.72f, 0.22f) * threads(turn(x, y) * 9f, q * 4.5f + 4f, 9).pow(1.2f) * 1.3f }; soft("Marbled ring") { x, y -> val q = l(x, y); sm(0.95f, 0.92f, q) * sm(0.52f, 0.55f, q) * (0.15f + 0.85f * (0.5f + 0.5f * sin(cloud(x * 2f + 9f, y * 2f + 5f) * 30f))) }; soft("Stone ring") { x, y -> val q = l(x, y); val t = turn(x, y) * 14f; val g = min(fr(t), 1f - fr(t)) * 2f; sm(0.95f, 0.9f, q) * sm(0.6f, 0.65f, q) * sm(0.06f, 0.22f, g) * (0.35f + 0.65f * cloud(x * 7f + 3f, y * 7f + 6f)) }; soft("Furry ring") { x, y -> val q = l(x, y); val h = around(x, y, 80, 0f, 2f); sm(0.24f * (0.4f + 0.6f * h), 0f, abs(q - 0.7f)) * (0.4f + 0.7f * around(x, y, 80, q * 2f, 14f)) * 1.5f }; soft("Smoke ring turning") { x, y -> val q = l(x, y); val t = fr(turn(x, y) + q * 0.45f); gl(q - 0.68f, 0.2f) * cloud(t * 6f, q * 7f + 3f, 6).pow(1.7f) * 2f }
    soft("Ring of light threads") { x, y -> val q = l(x, y); var m = 0f; for (k in 0..6) m += 0.55f * gl(q - 0.7f - 0.09f * sin(ang(x, y) * (3 + k % 3) + k * 0.9f), 0.018f); m }; soft("Ring of northern light") { x, y -> val q = l(x, y); val s = 0.58f + 0.03f * sin(ang(x, y) * 3f) + 0.02f * sin(ang(x, y) * 7f); sm(s - 0.02f, s + 0.02f, q) * exp(-(q - s).coerceAtLeast(0f) / 0.15f) * (0.35f + 0.8f * around(x, y, 60, 0f, 7f)) * sm(1.03f, 0.85f, q) }; soft("Ring of sound") { x, y -> val q = l(x, y); val t = turn(x, y) * 48f; val h = 0.05f + 0.24f * fr(sin(floor(t) * 12.99f) * 4375.5f); sm(0.46f, 0.3f, abs(fr(t) - 0.5f)) * sm(0.62f, 0.64f, q) * sm(0.66f + h, 0.64f + h, q) }; soft("Ring of scales") { x, y -> val q = l(x, y); val s = (q - 0.45f) / 0.125f; val r = floor(s); val t = fr(turn(x, y) * 26f + 0.5f * r) - 0.5f; if (r < 0f || r > 3f) 0f else sm(0.54f, 0.4f, hypot(t, max(0f, fr(s) - 0.5f))) * (0.2f + 0.8f * fr(s)) }; soft("Ring of cells") { x, y -> val q = l(x, y); val u = turn(x, y) * 26f; val v = q * 9f; var a = 9f; for (i in -1..1) for (j in -1..1) { val cx = floor(u) + i; val cy = floor(v) + j; val id = Math.floorMod(cx.toInt(), 26) * 7f + cy * 31f; a = min(a, hypot(u - cx - 0.15f - 0.7f * fr(sin(id) * 4375.5f), v - cy - 0.15f - 0.7f * fr(sin(id + 9f) * 4375.5f))) }; sm(0.96f, 0.9f, q) * sm(0.5f, 0.56f, q) * (0.1f + 1.1f * a) }

    check(out.size == 200) { "${out.size} circles: " + out.groupBy { it.cat }.map { "${it.key} ${it.value.size}" } }
    return out
}
