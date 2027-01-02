package com.subspace.stickerlab.anim

/** Distinct texture & stroke particle shapes (deduplicated from branch additions). */
internal fun moreParticleShapes5(): List<ParticleShapes.Def> {
    val out = ArrayList<ParticleShapes.Def>(5)
    val cat = "Textures & Strokes"
    fun add(name: String, ex: Float = 1.1f, ey: Float = 1.1f, draw: ShapePen.() -> Unit) {
        out += ParticleShapes.Def(name, cat, ex, ey) { c, p, r -> ShapePen(c, p, r).draw() }
    }

    add("Brush Dab") {
        at(0f, 0f, 1f, 25f) {
            fill("E 0 0 65 28")
            fill("E 32 10 22 14")
        }
    }
    add("Ink Splatter") {
        fill("O 0 0 38")
        for (k in 0 until 6) at(0f, 0f, 1f, k * 60f + 15f) { fill("O 0 -64 ${8 + (k % 3) * 4}") }
    }
    add("Chalk Scratches") {
        for (k in -2..2) line("M -76 ${k * 28} L 76 ${k * 28 + 10}", 7f)
    }
    add("Ember Flake") {
        fill("M 0 -86 L 30 -12 L 8 86 L -26 10 Z")
    }
    add("Smoke Puff") {
        fill("O -24 10 38 O 24 10 34 O 0 -22 42 O 0 24 30")
    }
    return out
}
