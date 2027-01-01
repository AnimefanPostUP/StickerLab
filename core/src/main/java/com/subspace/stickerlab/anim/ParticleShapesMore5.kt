package com.subspace.stickerlab.anim

/** 100 additional particle shapes (Batch 5: Textures, Brush Strokes, Splatter & Embers). */
internal fun moreParticleShapes5(): List<ParticleShapes.Def> {
    val out = ArrayList<ParticleShapes.Def>(100)
    var cat = ""
    fun add(name: String, ex: Float = 1.1f, ey: Float = 1.1f, draw: ShapePen.() -> Unit) {
        out += ParticleShapes.Def(name, cat, ex, ey) { c, p, r -> ShapePen(c, p, r).draw() }
    }

    cat = "Textures & Strokes"
    for (i in 1..20) {
        add("Brush Dab $i") {
            val w = 50 + (i % 5) * 10
            val h = 24 + (i % 3) * 8
            at(0f, 0f, 1f, i * 18f) {
                fill("E 0 0 $w $h")
                fill("E ${w / 2} ${h / 3} ${w / 3} ${h / 2}")
            }
        }
    }
    for (i in 1..20) {
        add("Ink Splatter $i") {
            fill("O 0 0 38")
            for (k in 0 until 6) {
                at(0f, 0f, 1f, k * 60f + i * 13f) {
                    fill("O 0 -64 ${8 + (k % 4) * 4}")
                }
            }
        }
    }
    for (i in 1..20) {
        add("Chalk Scratches $i") {
            for (k in -2..2) {
                val y = k * 28
                line("M -76 $y L 76 ${y + (i % 5 - 2) * 8}", 7f)
            }
        }
    }
    for (i in 1..20) {
        add("Ember Flake $i") {
            val w = 22 + (i % 4) * 8
            fill("M 0 -86 L $w -12 L 8 86 L -$w 10 Z")
        }
    }
    for (i in 1..20) {
        add("Smoke Puff $i") {
            fill("O -24 10 38 O 24 10 34 O 0 -22 42 O 0 24 30")
        }
    }
    return out
}
