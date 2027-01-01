package com.subspace.stickerlab.anim

import kotlin.math.cos
import kotlin.math.sin

/** 100 additional particle shapes (Batch 4: Tech, Pixels, Glitches & Circuits). */
internal fun moreParticleShapes4(): List<ParticleShapes.Def> {
    val out = ArrayList<ParticleShapes.Def>(100)
    var cat = ""
    fun add(name: String, ex: Float = 1.1f, ey: Float = 1.1f, draw: ShapePen.() -> Unit) {
        out += ParticleShapes.Def(name, cat, ex, ey) { c, p, r -> ShapePen(c, p, r).draw() }
    }

    cat = "Tech & Glitch"
    for (i in 1..20) {
        add("Pixel Cluster $i") {
            val s = 26
            for (k in 0 until 5) {
                val x = (((i * 17 + k * 31) % 5) - 2) * s
                val y = (((i * 23 + k * 13) % 5) - 2) * s
                fill("M ${x - 12} ${y - 12} L ${x + 12} ${y - 12} L ${x + 12} ${y + 12} L ${x - 12} ${y + 12} Z")
            }
        }
    }
    for (i in 1..20) {
        add("Circuit Node $i") {
            fill("O 0 0 24")
            line("M 24 0 L 84 0 M -24 0 L -84 0 M 0 24 L 0 84", 8f)
            fill("O 84 0 12 O -84 0 12 O 0 84 12")
        }
    }
    for (i in 1..20) {
        add("Glitch Bar $i") {
            for (k in -2..2) {
                val y = k * 32
                val w = 35 + ((i * 13 + k * 19) % 50)
                val off = ((i + k) % 3 - 1) * 18
                fill("M ${off - w} ${y - 9} L ${off + w} ${y - 9} L ${off + w} ${y + 9} L ${off - w} ${y + 9} Z")
            }
        }
    }
    for (i in 1..20) {
        add("Radar Arc $i") {
            line("O 0 0 86 O 0 0 56 O 0 0 26", 6f)
            val a = i * 0.4
            line("M 0 0 L ${(cos(a) * 86).toInt()} ${(sin(a) * 86).toInt()}", 8f)
        }
    }
    for (i in 1..20) {
        add("Bracket Frame $i") {
            val g = 34 + (i % 4) * 8
            line("M -$g -80 L -80 -80 L -80 -$g M $g -80 L 80 -80 L 80 -$g M -$g 80 L -80 80 L -80 $g M $g 80 L 80 80 L 80 $g", 10f)
        }
    }
    return out
}
