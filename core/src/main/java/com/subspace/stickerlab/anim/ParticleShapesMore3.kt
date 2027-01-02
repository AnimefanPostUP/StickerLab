package com.subspace.stickerlab.anim

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Distinct cosmic & magic particle shapes (deduplicated from branch additions). */
internal fun moreParticleShapes3(): List<ParticleShapes.Def> {
    val out = ArrayList<ParticleShapes.Def>(5)
    val cat = "Cosmic & Magic"
    fun add(name: String, ex: Float = 1.1f, ey: Float = 1.1f, draw: ShapePen.() -> Unit) {
        out += ParticleShapes.Def(name, cat, ex, ey) { c, p, r -> ShapePen(c, p, r).draw() }
    }

    add("Nova Spark") {
        for (k in 0 until 6) at(0f, 0f, 1f, k * 60f) { fill("M 0 -94 L 10 -14 L 0 0 L -10 -14 Z") }
        fill("O 0 0 18")
    }
    add("Orbit Ring") {
        line("E 0 0 88 34", 7f)
        fill("O 0 0 24 O 76 22 12")
    }
    add("Crescent Moon") {
        fill("M 0 -86 C 58 -86 86 -40 86 0 C 86 40 58 86 0 86 C 34 66 34 -66 0 -86 Z")
    }
    add("Rune Sigil") {
        line("O 0 0 84", 7f)
        val sb = StringBuilder()
        for (k in 0 until 5) {
            val a = k * 2.0 * PI / 5 - PI / 2
            sb.append("M 0 0 L ${(cos(a) * 80).toInt()} ${(sin(a) * 80).toInt()} ")
        }
        line(sb.toString(), 7f)
    }
    add("Comet Trail") {
        fill("O -45 0 28")
        fill("M -45 -28 L 92 -4 L 92 4 L -45 28 Z")
    }
    return out
}
