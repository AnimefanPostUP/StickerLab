package com.subspace.stickerlab.anim

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Distinct geometric & star particle shapes (deduplicated from branch additions). */
internal fun moreParticleShapes1(): List<ParticleShapes.Def> {
    val out = ArrayList<ParticleShapes.Def>(10)
    val cat = "Geo & Stars"
    fun add(name: String, ex: Float = 1.1f, ey: Float = 1.1f, draw: ShapePen.() -> Unit) {
        out += ParticleShapes.Def(name, cat, ex, ey) { c, p, r -> ShapePen(c, p, r).draw() }
    }

    add("Hollow Hexagon") {
        val sb = StringBuilder()
        for (i in 0 until 6) {
            val a = i * 2.0 * PI / 6 - PI / 2
            sb.append(if (i == 0) "M " else "L ").append("${(cos(a) * 88).toInt()} ${(sin(a) * 88).toInt()} ")
        }
        line(sb.append("Z").toString(), 12f)
    }
    add("Double Polygon") {
        val sb = StringBuilder()
        for (i in 0 until 5) {
            val a = i * 2.0 * PI / 5 - PI / 2
            sb.append(if (i == 0) "M " else "L ").append("${(cos(a) * 90).toInt()} ${(sin(a) * 90).toInt()} ")
        }
        sb.append("Z ")
        for (i in 0 until 5) {
            val a = i * 2.0 * PI / 5 - PI / 2
            sb.append(if (i == 0) "M " else "L ").append("${(cos(a) * 52).toInt()} ${(sin(a) * 52).toInt()} ")
        }
        line(sb.append("Z").toString(), 9f)
    }
    add("Star Burst") {
        val sb = StringBuilder()
        for (i in 0 until 16) {
            val a = i * PI / 8 - PI / 2
            val rr = if (i % 2 == 0) 94f else 32f
            sb.append(if (i == 0) "M " else "L ").append("${(cos(a) * rr).toInt()} ${(sin(a) * rr).toInt()} ")
        }
        fill(sb.append("Z").toString())
    }
    add("Pinwheel") {
        for (i in 0 until 6) {
            at(0f, 0f, 1f, i * 60f) { fill("M 0 0 L 24 -86 L 52 -66 Z") }
        }
    }
    add("Concentric Rings") {
        for (k in 1..3) line("O 0 0 ${30 * k}", 8f)
    }
    add("Arc Slice") {
        fill("M 0 0 L 92 0 L 0 92 Z")
        line("O 0 0 45", 8f)
    }
    add("Crosshair") {
        line("M -24 0 L -90 0 M 24 0 L 90 0 M 0 -24 L 0 -90 M 0 24 L 0 90", 9f)
        line("O 0 0 52", 7f)
    }
    add("Diamond Cut") {
        fill("M 0 -94 L 65 0 L 0 94 L -65 0 Z")
        line("M 0 -64 L 39 0 L 0 64 L -39 0 Z", 6f)
    }
    add("Grid Tile") {
        for (gx in 0 until 3) for (gy in 0 until 3) {
            if ((gx + gy) % 2 == 0) {
                val x = -50 + gx * 50; val y = -50 + gy * 50
                fill("M ${x - 18} ${y - 18} L ${x + 18} ${y - 18} L ${x + 18} ${y + 18} L ${x - 18} ${y + 18} Z")
            }
        }
    }
    add("Spiral Ring") {
        line(spiral(8f, 88f, 2.2f), 8f)
    }
    return out
}
