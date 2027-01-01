package com.subspace.stickerlab.anim

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 100 additional particle shapes (Batch 2: Organic, Blobs, Petals & Leaves). */
internal fun moreParticleShapes2(): List<ParticleShapes.Def> {
    val out = ArrayList<ParticleShapes.Def>(100)
    var cat = ""
    fun add(name: String, ex: Float = 1.1f, ey: Float = 1.1f, draw: ShapePen.() -> Unit) {
        out += ParticleShapes.Def(name, cat, ex, ey) { c, p, r -> ShapePen(c, p, r).draw() }
    }

    cat = "Organic & Nature"
    for (i in 1..20) {
        add("Petal Flower $i") {
            val petals = (i % 6) + 4
            for (k in 0 until petals) {
                at(0f, 0f, 1f, k * (360f / petals)) {
                    fill("E 0 -52 ${22 - (i % 3) * 3} 38")
                }
            }
            fill("O 0 0 22")
        }
    }
    for (i in 1..20) {
        add("Organic Blob $i") {
            val sb = StringBuilder()
            val n = 24
            for (k in 0 until n) {
                val a = k * 2.0 * PI / n
                val r = 68f + 22f * sin(a * ((i % 4) + 2) + i) + 10f * cos(a * 5.0)
                val x = (cos(a) * r).toInt(); val y = (sin(a) * r).toInt()
                sb.append(if (k == 0) "M $x $y " else "L $x $y ")
            }
            sb.append("Z")
            fill(sb.toString())
        }
    }
    for (i in 1..20) {
        add("Leaf Variant $i") {
            val w = 32 + (i % 5) * 8
            fill("M 0 -92 C $w -40 $w 40 0 92 C -$w 40 -$w -40 0 -92 Z")
            line("M 0 -70 L 0 90 M 0 -20 L ${(w * 0.5f).toInt()} -40 M 0 15 L ${-(w * 0.5f).toInt()} -5", 6f)
        }
    }
    for (i in 1..20) {
        add("Splash Drop $i") {
            val n = (i % 5) + 4
            fill("O 0 0 44")
            for (k in 0 until n) {
                at(0f, 0f, 1f, k * (360f / n) + i * 11f) {
                    fill("O 0 -72 ${10 + (k % 3) * 4}")
                }
            }
        }
    }
    for (i in 1..20) {
        add("Cloud Puff $i") {
            val w = 40 + (i % 4) * 8
            fill("O 0 -10 $w O -${(w * 0.7f).toInt()} 14 ${(w * 0.7f).toInt()} O ${(w * 0.7f).toInt()} 14 ${(w * 0.7f).toInt()} E 0 28 ${(w * 1.1f).toInt()} 24")
        }
    }
    return out
}
