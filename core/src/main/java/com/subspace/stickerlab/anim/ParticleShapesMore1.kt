package com.subspace.stickerlab.anim

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 100 additional particle shapes (Batch 1: Geometric, Polygons, Stars & Rings). */
internal fun moreParticleShapes1(): List<ParticleShapes.Def> {
    val out = ArrayList<ParticleShapes.Def>(100)
    var cat = ""
    fun add(name: String, ex: Float = 1.1f, ey: Float = 1.1f, draw: ShapePen.() -> Unit) {
        out += ParticleShapes.Def(name, cat, ex, ey) { c, p, r -> ShapePen(c, p, r).draw() }
    }

    cat = "Geo & Stars"
    for (n in 3..12) {
        add("Hollow $n-gon") {
            val sb = StringBuilder()
            for (i in 0 until n) {
                val a = i * 2.0 * PI / n - PI / 2
                val x = (cos(a) * 88).toInt(); val y = (sin(a) * 88).toInt()
                sb.append(if (i == 0) "M $x $y " else "L $x $y ")
            }
            sb.append("Z")
            line(sb.toString(), 12f)
        }
    }
    for (n in 3..12) {
        add("Double $n-gon") {
            val sb = StringBuilder()
            for (i in 0 until n) {
                val a = i * 2.0 * PI / n - PI / 2
                val x = (cos(a) * 90).toInt(); val y = (sin(a) * 90).toInt()
                sb.append(if (i == 0) "M $x $y " else "L $x $y ")
            }
            sb.append("Z ")
            for (i in 0 until n) {
                val a = i * 2.0 * PI / n - PI / 2
                val x = (cos(a) * 52).toInt(); val y = (sin(a) * 52).toInt()
                sb.append(if (i == 0) "M $x $y " else "L $x $y ")
            }
            sb.append("Z")
            line(sb.toString(), 9f)
        }
    }
    for (n in 4..13) {
        add("Burst $n-pt") {
            val sb = StringBuilder()
            val pts = n * 2
            for (i in 0 until pts) {
                val a = i * PI / n - PI / 2
                val rr = if (i % 2 == 0) 94f else 32f
                val x = (cos(a) * rr).toInt(); val y = (sin(a) * rr).toInt()
                sb.append(if (i == 0) "M $x $y " else "L $x $y ")
            }
            sb.append("Z")
            fill(sb.toString())
        }
    }
    for (n in 4..13) {
        add("Pinwheel $n") {
            for (i in 0 until n) {
                at(0f, 0f, 1f, i * (360f / n)) {
                    fill("M 0 0 L 24 -86 L 52 -66 Z")
                }
            }
        }
    }
    for (i in 1..10) {
        add("Concentric $i") {
            val count = (i % 4) + 2
            for (k in 1..count) {
                val rr = (90f * k / count).toInt()
                line("O 0 0 $rr", 8f)
            }
        }
    }
    for (i in 1..10) {
        add("Arc Slice $i") {
            val a0 = i * 15f
            val sw = 60f + (i % 5) * 35f
            val r0 = 30f + (i % 3) * 15f
            val r1 = 92f
            val x0 = (cos(Math.toRadians(a0.toDouble())) * r1).toInt()
            val y0 = (sin(Math.toRadians(a0.toDouble())) * r1).toInt()
            val x1 = (cos(Math.toRadians((a0 + sw).toDouble())) * r1).toInt()
            val y1 = (sin(Math.toRadians((a0 + sw).toDouble())) * r1).toInt()
            fill("M 0 0 L $x0 $y0 L $x1 $y1 Z")
            line("O 0 0 ${r0.toInt()}", 8f)
        }
    }
    for (i in 1..10) {
        add("Crosshair $i") {
            val gap = 16 + i * 3
            line("M -$gap 0 L -90 0 M $gap 0 L 90 0 M 0 -$gap L 0 -90 M 0 $gap L 0 90", 9f)
            line("O 0 0 ${36 + i * 4}", 7f)
        }
    }
    for (i in 1..10) {
        add("Diamond Cut $i") {
            val w = 45 + (i % 5) * 10
            fill("M 0 -94 L $w 0 L 0 94 L -$w 0 Z")
            line("M 0 -64 L ${(w * 0.6f).toInt()} 0 L 0 64 L ${-(w * 0.6f).toInt()} 0 Z", 6f)
        }
    }
    for (i in 1..10) {
        add("Grid Tile $i") {
            val n = (i % 3) + 2
            val step = 150f / n
            for (gx in 0 until n) for (gy in 0 until n) {
                if ((gx + gy + i) % 2 == 0) {
                    val x = (-75f + gx * step + step * 0.5f).toInt()
                    val y = (-75f + gy * step + step * 0.5f).toInt()
                    val s = (step * 0.36f).toInt()
                    fill("M ${x - s} ${y - s} L ${x + s} ${y - s} L ${x + s} ${y + s} L ${x - s} ${y + s} Z")
                }
            }
        }
    }
    for (i in 1..10) {
        add("Spiral Ring $i") {
            line(spiral(8f, 88f, 1.5f + i * 0.2f), 8f)
        }
    }
    return out
}
