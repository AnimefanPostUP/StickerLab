package com.subspace.stickerlab.anim

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Distinct organic & nature particle shapes (deduplicated from branch additions). */
internal fun moreParticleShapes2(): List<ParticleShapes.Def> {
    val out = ArrayList<ParticleShapes.Def>(5)
    val cat = "Organic & Nature"
    fun add(name: String, ex: Float = 1.1f, ey: Float = 1.1f, draw: ShapePen.() -> Unit) {
        out += ParticleShapes.Def(name, cat, ex, ey) { c, p, r -> ShapePen(c, p, r).draw() }
    }

    add("Petal Flower") {
        for (k in 0 until 6) at(0f, 0f, 1f, k * 60f) { fill("E 0 -52 18 38") }
        fill("O 0 0 22")
    }
    add("Organic Blob") {
        val sb = StringBuilder()
        for (k in 0 until 24) {
            val a = k * 2.0 * PI / 24
            val r = 68f + 22f * sin(a * 3.0) + 10f * cos(a * 5.0)
            sb.append(if (k == 0) "M " else "L ").append("${(cos(a) * r).toInt()} ${(sin(a) * r).toInt()} ")
        }
        fill(sb.append("Z").toString())
    }
    add("Veined Leaf") {
        fill("M 0 -92 C 48 -40 48 40 0 92 C -48 40 -48 -40 0 -92 Z")
        line("M 0 -70 L 0 90 M 0 -20 L 24 -40 M 0 15 L -24 -5", 6f)
    }
    add("Splash Drop") {
        fill("O 0 0 44")
        for (k in 0 until 6) at(0f, 0f, 1f, k * 60f) { fill("O 0 -72 12") }
    }
    add("Cloud Puff") {
        fill("O 0 -10 46 O -32 14 32 O 32 14 32 E 0 28 50 24")
    }
    return out
}
