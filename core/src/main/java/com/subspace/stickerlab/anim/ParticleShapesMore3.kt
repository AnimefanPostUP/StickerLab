package com.subspace.stickerlab.anim

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 100 additional particle shapes (Batch 3: Cosmic, Sparks, Runes & Magic). */
internal fun moreParticleShapes3(): List<ParticleShapes.Def> {
    val out = ArrayList<ParticleShapes.Def>(100)
    var cat = ""
    fun add(name: String, ex: Float = 1.1f, ey: Float = 1.1f, draw: ShapePen.() -> Unit) {
        out += ParticleShapes.Def(name, cat, ex, ey) { c, p, r -> ShapePen(c, p, r).draw() }
    }

    cat = "Cosmic & Magic"
    for (i in 1..20) {
        add("Nova Spark $i") {
            val rays = (i % 5) + 4
            for (k in 0 until rays) {
                at(0f, 0f, 1f, k * (360f / rays)) {
                    fill("M 0 -94 L 10 -14 L 0 0 L -10 -14 Z")
                }
            }
            fill("O 0 0 18")
        }
    }
    for (i in 1..20) {
        add("Orbit Ring $i") {
            line("E 0 0 88 ${28 + (i % 4) * 10}", 7f)
            fill("O 0 0 ${22 + (i % 3) * 6}")
            val a = i * 0.5
            fill("O ${(cos(a) * 88).toInt()} ${(sin(a) * 38).toInt()} 12")
        }
    }
    for (i in 1..20) {
        add("Crescent $i") {
            val off = 22 + (i % 5) * 6
            fill("M 0 -86 C 58 -86 86 -40 86 0 C 86 40 58 86 0 86 C $off 66 $off -66 0 -86 Z")
        }
    }
    for (i in 1..20) {
        add("Rune Sigil $i") {
            val n = (i % 4) + 3
            line("O 0 0 84", 7f)
            val sb = StringBuilder()
            for (k in 0 until n) {
                val a = k * 2.0 * PI / n - PI / 2
                val x = (cos(a) * 80).toInt(); val y = (sin(a) * 80).toInt()
                sb.append("M 0 0 L $x $y ")
            }
            line(sb.toString(), 7f)
        }
    }
    for (i in 1..20) {
        add("Comet Trail $i") {
            val w = 24 + (i % 4) * 6
            fill("O -45 0 $w")
            fill("M -45 -$w L 92 -4 L 92 4 L -45 $w Z")
        }
    }
    return out
}
