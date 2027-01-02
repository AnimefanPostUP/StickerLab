package com.subspace.stickerlab.anim

/** Distinct tech & glitch particle shapes (deduplicated from branch additions). */
internal fun moreParticleShapes4(): List<ParticleShapes.Def> {
    val out = ArrayList<ParticleShapes.Def>(5)
    val cat = "Tech & Glitch"
    fun add(name: String, ex: Float = 1.1f, ey: Float = 1.1f, draw: ShapePen.() -> Unit) {
        out += ParticleShapes.Def(name, cat, ex, ey) { c, p, r -> ShapePen(c, p, r).draw() }
    }

    add("Pixel Cluster") {
        fill("M -38 -38 L -14 -38 L -14 -14 L -38 -14 Z M 14 -38 L 38 -38 L 38 -14 L 14 -14 Z M -12 -12 L 12 -12 L 12 12 L -12 12 Z M -38 14 L -14 14 L -14 38 L -38 38 Z")
    }
    add("Circuit Node") {
        fill("O 0 0 24")
        line("M 24 0 L 84 0 M -24 0 L -84 0 M 0 24 L 0 84", 8f)
        fill("O 84 0 12 O -84 0 12 O 0 84 12")
    }
    add("Glitch Bars") {
        for (k in -2..2) {
            val y = k * 32; val w = 35 + ((k + 3) * 19) % 50; val off = (k % 3) * 16
            fill("M ${off - w} ${y - 9} L ${off + w} ${y - 9} L ${off + w} ${y + 9} L ${off - w} ${y + 9} Z")
        }
    }
    add("Radar Arc") {
        line("O 0 0 86 O 0 0 56 O 0 0 26", 6f)
        line("M 0 0 L 62 -60", 8f)
    }
    add("Bracket Frame") {
        line("M -42 -80 L -80 -80 L -80 -42 M 42 -80 L 80 -80 L 80 -42 M -42 80 L -80 80 L -80 42 M 42 80 L 80 80 L 80 42", 10f)
    }
    return out
}
