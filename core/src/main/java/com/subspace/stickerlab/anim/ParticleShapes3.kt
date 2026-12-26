package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.Path
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/** Two hundred round ones for [ParticleShapes]: the same rules (never reorder or remove one). 100 units = the radius. */
internal fun roundParticleShapes(): List<ParticleShapes.Def> {
    val out = ArrayList<ParticleShapes.Def>()
    var cat = ""
    fun add(name: String, ex: Float = 1.05f, ey: Float = 1.05f, draw: ShapePen.() -> Unit) { out += ParticleShapes.Def(name, cat, ex, ey) { c, p, r -> ShapePen(c, p, r).draw() } }
    val tau = 6.2831855f
    fun rnd(i: Int): Float { val s = sin(i * 12.9898f + 2.7f) * 43758.547f; return s - floor(s) }
    fun x(deg: Float, r: Float) = cos(deg / 360f * tau) * r
    fun y(deg: Float, r: Float) = sin(deg / 360f * tau) * r
    /** An arc of radius [r] from [from] over [sweep] degrees (0 = right, clockwise), as a curve. */
    fun arc(r: Float, from: Float, sweep: Float, cx: Float = 0f, cy: Float = 0f): String = StringBuilder("M").apply {
        val n = (abs(sweep) / 6f).toInt().coerceAtLeast(3)
        for (i in 0..n) { val a = from + sweep * i / n; append(" ${cx + x(a, r)} ${cy + y(a, r)}") }
    }.toString()
    /** A piece of a ring between [r0] and [r1]; [r0] 0 = of a disc. */
    fun piece(r0: Float, r1: Float, from: Float, sweep: Float): String = StringBuilder("M").apply {
        val n = (abs(sweep) / 5f).toInt().coerceAtLeast(3)
        for (i in 0..n) { val a = from + sweep * i / n; append(" ${x(a, r1)} ${y(a, r1)}") }
        if (r0 <= 0f) append(" 0 0") else for (i in n downTo 0) { val a = from + sweep * i / n; append(" ${x(a, r0)} ${y(a, r0)}") }
        append(" Z")
    }.toString()
    /** A closed line around the middle, [f] = its radius at 0..1 of the way. */
    fun loop(n: Int = 180, f: (Float) -> Float): String = StringBuilder("M").apply { for (i in 0 until n) { val q = i / n.toFloat(); append(" ${cos(q * tau) * f(q)} ${sin(q * tau) * f(q)}") }; append(" Z") }.toString()
    /** [f] only inside a disc of radius [r]. */
    fun ShapePen.inside(r: Float, f: ShapePen.() -> Unit) { c.save(); c.clipPath(path("O 0 0 $r")); f(); c.restore() }
    fun ShapePen.erase(f: ShapePen.() -> Unit) { p.blendMode = BlendMode.DST_OUT; f(); p.blendMode = null }
    /** A ring that is soft on both sides. */
    fun ShapePen.softRing(r: Float, wide: Float, a: Float = 1f) { for (i in 0 until 6) line("O 0 0 $r", wide * (1f - i / 6f), a * 0.3f) }

    cat = "Discs"
    add("Soft-edged disc") { glow(0f, 0f, 100f, 1f, 0.8f) }
    add("Half disc left") { fill(piece(0f, 96f, 90f, 180f)) }
    add("Three-quarter disc") { fill(piece(0f, 96f, 0f, 270f)) }
    add("Pac disc") { fill(piece(0f, 96f, 32f, 296f)) }
    add("Bitten disc") { fill("O 0 0 96", path("O 82 -58 44")) }
    add("Split disc") { fill("O 0 0 96", path("R -6 -100 6 100")) }
    add("Quartered disc") { fill("O 0 0 96", path("R -6 -100 6 100"), path("R -100 -6 100 6")) }
    add("Disc in six") { fill("O 0 0 96", lines("M -100 0 L 100 0 M -50 -87 L 50 87 M -50 87 L 50 -87", 10f, false)) }
    add("Slit disc") { fill("O 0 0 96", lines("M -60 60 L 60 -60", 14f)) }
    add("Disc with ring gap") { fill("O 0 0 97 O 0 0 78 O 0 0 64") }
    add("Pierced disc") { fill("O 0 0 96 O 0 0 22") }
    add("Off-center hole") { fill("O 0 0 96 O 28 -26 40") }
    add("Moon disc") { fill("O 0 0 96", path("O 34 -14 80")) }
    add("Gibbous disc") { fill("O 0 0 96", path("O 104 -30 62")) }
    add("Fading disc") { fade("O 0 0 96", 0f, -96f, 0f, 96f, 1f, 0.05f) }
    add("Two-tone disc") { fill("O 0 0 96", a = 0.45f); fill(piece(0f, 96f, -45f, 180f)) }
    add("Slipped halves") { inside(100f) { }; at(-14f, 0f) { fill(piece(0f, 82f, 180f, 180f)) }; at(14f, 8f) { fill(piece(0f, 82f, 0f, 180f)) } }
    add("Quarter turns") { for (i in 0 until 4) fill(piece(0f, if (i % 2 == 0) 97f else 66f, i * 90f, 90f)) }
    add("Eclipse") { softRing(80f, 44f); erase { fill("O 0 0 72") }; line("O 0 0 73", 5f) }
    add("Layered disc") { fill("O 0 0 97", a = 0.3f); fill("O 0 0 70", a = 0.5f); fill("O 0 0 42") }
    add("Stepped disc") { for (i in 0 until 5) fill("O ${-i * 9f} ${-i * 9f} ${97f - i * 18f}", a = 0.32f) }
    add("Blurred half") { fade("O 0 0 96", -30f, 0f, 40f, 0f, 1f, 0f) }
    add("Dented disc") { fill(loop { 88f - 14f * maxOf(0f, 1f - abs(it - 0.75f) * 14f) + 6f * sin(it * tau) }) }
    add("Pebble") { fill(loop { 82f + 9f * sin(it * tau * 2f + 0.6f) + 6f * sin(it * tau * 3f + 2f) }) }
    add("Scalloped disc") { fill(loop(240) { 82f + 14f * abs(sin(it * tau * 6f)) }) }

    cat = "Rings"
    add("Thin ring") { line("O 0 0 95", 5f) }
    add("Bold ring") { line("O 0 0 74", 44f) }
    add("Soft ring") { softRing(66f, 62f) }
    add("Neon ring") { softRing(74f, 48f, 0.8f); line("O 0 0 74", 9f) }
    add("Triple ring") { for (r in listOf(92f, 64f, 36f)) line("O 0 0 $r", 11f) }
    add("Fading rings") { for (i in 0 until 5) line("O 0 0 ${18f + i * 19f}", 8f, 1f - i * 0.18f) }
    add("Thick and thin rings") { line("O 0 0 86", 20f); line("O 0 0 62", 6f) }
    add("Broken ring") { line(arc(84f, 20f, 320f), 18f) }
    add("Half ring") { line(arc(80f, 180f, 180f), 22f) }
    add("Two half rings") { line(arc(82f, 12f, 156f), 18f); line(arc(82f, 192f, 156f), 18f) }
    add("Ring in three") { for (i in 0 until 3) line(arc(82f, i * 120f + 14f, 92f), 20f, 1f, false) }
    add("Ring in eight") { for (i in 0 until 8) line(arc(82f, i * 45f + 6f, 33f), 22f, 1f, false) }
    add("Loading ring") { for (i in 0 until 40) line(arc(80f, i * 9f, 10f), 22f, (i + 1) / 40f, false) }
    add("Swelling ring") { fill(Path().apply { op(path("O 0 0 97"), path("O 18 0 72"), Path.Op.DIFFERENCE) }) }
    add("Wavy ring") { line(loop { 80f + 9f * sin(it * tau * 9f) }, 12f) }
    add("Zigzag ring") { line(loop(36) { if (Math.round(it * 36) % 2 == 0) 92f else 72f }, 9f) }
    add("Twin wave ring") { for (k in 0..1) line(loop(240) { 78f + 13f * sin(it * tau * 8f + k * tau / 2f) }, 8f) }
    add("Linked rings", 1.35f, 0.8f) { line("O -52 0 60", 15f); line("O 52 0 60", 15f) }
    add("Tilted ring", 1.05f, 0.6f) { fill("E 0 0 98 52 E 0 0 78 34") }
    add("Crossed rings") { line("E 0 0 92 34", 9f); line("E 0 0 34 92", 9f) }
    add("Ring with gem") { line("O 0 16 72", 14f); fill("M -26 -74 L -14 -92 L 14 -92 L 26 -74 L 0 -50 Z") }
    add("Ring with ticks") { line("O 0 0 92", 7f); around(12) { line("M 0 -80 L 0 ${if (it % 3 == 0) -56 else -68}", 8f) } }
    add("Orbit ring") { line("O 0 0 78", 6f); fill("O 55 -55 20"); fill("O 0 0 30") }
    add("Offset rings") { for (i in 0 until 4) line("O 0 ${i * 13f} ${93f - i * 20f - (if (i == 0) 0f else 1f)}", 7f) }
    add("Rough ring") { for (k in 0 until 3) line(loop(70) { 80f + 9f * (rnd((it * 70).toInt() + k * 91) - 0.5f) + k * 4f }, 6f, 0.8f) }

    cat = "Round glows"
    add("Faint glow") { glow(0f, 0f, 100f, 0.5f) }
    add("Bright core glow") { glow(0f, 0f, 100f, 0.55f); glow(0f, 0f, 40f, 1f, 0.6f) }
    add("Pinpoint glow") { glow(0f, 0f, 100f, 0.35f); fill("O 0 0 12") }
    add("Wide halo") { softRing(72f, 54f, 0.7f); fill("O 0 0 20") }
    add("Glow with rim") { glow(0f, 0f, 96f, 0.6f); line("O 0 0 92", 7f) }
    add("Hollow glow") { glow(0f, 0f, 100f, 1f, 0.3f); erase { glow(0f, 0f, 62f, 1f, 0.2f) } }
    add("Bokeh rim") { fill("O 0 0 94", a = 0.35f); line("O 0 0 91", 7f, 0.9f) }
    add("Bokeh rings") { fill("O 0 0 94", a = 0.28f); for (r in listOf(88f, 68f, 48f, 28f)) line("O 0 0 $r", 5f, 0.45f) }
    add("Cat-eye bokeh") { c.save(); c.clipPath(path("O -30 0 96")); fill("O 26 0 72", a = 0.55f); line("O 26 0 70", 6f); c.restore(); line(arc(96f, -48f, 96f, -30f), 6f) }
    add("Glow cluster") { for ((x, y, r) in listOf(Triple(-36f, -22f, 58f), Triple(38f, -34f, 48f), Triple(14f, 38f, 56f))) glow(x, y, r, 0.8f, 0.2f) }
    add("Twin glow", 1.4f, 0.75f) { glow(-60f, 0f, 70f, 1f, 0.2f); glow(60f, 0f, 70f, 1f, 0.2f) }
    add("Lens ghost") { fill("O 0 0 80", a = 0.3f); glow(0f, 0f, 100f, 0.3f, 0.5f); line("O 0 0 80", 4f, 0.7f) }
    add("Eight-ray glow") { glow(0f, 0f, 70f, 0.9f, 0.1f); around(8) { fade("M -5 0 L 0 -100 L 5 0 Z", 0f, 0f, 0f, -100f, 1f, 0f) } }
    add("Fine-ray glow") { glow(0f, 0f, 60f, 1f, 0.15f); around(24) { fade("M -2.5 0 L 0 -${70 + (it * 7) % 30} L 2.5 0 Z", 0f, 0f, 0f, -98f, 0.9f, 0.1f) } }
    add("Cross glow") { glow(0f, 0f, 74f, 0.8f, 0.08f); around(4) { fade("M -8 0 L 0 -100 L 8 0 Z", 0f, 0f, 0f, -100f, 1f, 0f) } }
    add("Firefly") { glow(0f, 0f, 100f, 0.45f); glow(0f, 0f, 36f, 1f, 0.35f); glow(0f, 0f, 60f, 0.4f) }
    add("Moonlight") { glow(0f, 0f, 100f, 0.5f, 0.35f); fill("O 0 0 52"); erase { fill("O -16 -14 11 O 18 10 14 O -10 24 7", a = 0.3f) } }
    add("Corona") { softRing(62f, 58f, 0.9f); erase { fill("O 0 0 50") }; around(16) { fade("M -7 -48 L ${(it % 3 - 1) * 5} -${84 + (it * 5) % 16} L 7 -48 Z", 0f, -48f, 0f, -98f, 0.8f, 0f) } }
    add("Glow on one side") { inside(94f) { glow(-52f, -52f, 170f, 1f) } }
    add("Rim light") { fill("O 0 0 94", a = 0.12f); inside(94f) { fill("O 0 0 95", path("O 24 24 94")) } }
    add("Pulsing glow") { for (i in 0 until 4) glow(0f, 0f, 100f - i * 22f, 0.38f, 0.75f) }
    add("Hazy orb") { glow(0f, 0f, 100f, 0.6f, 0.55f); glow(-26f, -28f, 44f, 0.8f) }
    add("Speckled glow") { glow(0f, 0f, 100f, 0.6f); for (i in 0 until 26) { val a = rnd(i) * 360f; val d = sqrt(rnd(i + 40)) * 82f; fill("O ${x(a, d)} ${y(a, d)} ${1.8f + 3.4f * rnd(i + 80)}") } }
    add("Glow with sparkle") { glow(0f, 0f, 100f, 0.6f); fill("M 0 -72 Q 5 -5 72 0 Q 5 5 0 72 Q -5 5 -72 0 Q -5 -5 0 -72 Z") }
    add("Black hole") { softRing(66f, 60f); erase { fill("O 0 0 46") }; line("O 0 0 47", 6f); line("E 0 0 98 12", 6f, 0.9f); erase { fill("O 0 0 43") } }

    cat = "Dot circles"
    fun ShapePen.dots(n: Int, r: Float, size: Float, turn: Float = 0f, a: Float = 1f) { for (i in 0 until n) { val q = turn + 360f * i / n; fill("O ${x(q, r)} ${y(q, r)} $size", a = a) } }
    add("Six dots") { dots(6, 72f, 24f) }
    add("Eight dots") { dots(8, 78f, 19f) }
    add("Twelve dots") { dots(12, 84f, 13f) }
    add("Fine dot ring") { dots(28, 90f, 6f) }
    add("Two dot rings") { dots(16, 86f, 10f); dots(9, 52f, 10f) }
    add("Three dot rings") { dots(20, 90f, 7f); dots(14, 64f, 7f); dots(8, 38f, 7f) }
    add("Dot flower") { dots(6, 54f, 30f); fill("O 0 0 20") }
    add("Dots and disc") { fill("O 0 0 46"); dots(12, 78f, 11f) }
    add("Dots and ring") { line("O 0 0 58", 10f); dots(14, 86f, 9f) }
    add("Growing dots") { for (i in 0 until 10) { val q = i * 36f - 90f; fill("O ${x(q, 76f)} ${y(q, 76f)} ${4f + i * 2f}") } }
    add("Loading dots") { for (i in 0 until 8) { val q = i * 45f - 90f; fill("O ${x(q, 76f)} ${y(q, 76f)} 18", a = 0.12f + i * 0.125f) } }
    add("Big and small dots ring") { for (i in 0 until 16) { val q = i * 22.5f; fill("O ${x(q, 82f)} ${y(q, 82f)} ${if (i % 2 == 0) 14 else 7}") } }
    add("Round halftone") { for (j in -5..5) for (i in -5..5) { val xx = i * 18f + (j and 1) * 9f; val yy = j * 16f; val d = sqrt(xx * xx + yy * yy) / 98f; if (d < 0.98f) fill("O $xx $yy ${9.2f * (1f - d * 0.85f)}") } }
    add("Halftone rim") { for (k in 0 until 5) dots(26, 92f - k * 14f, 8f - k * 1.5f, k * 7f) }
    add("Dot sunflower") { for (i in 1..70) { val q = i * 137.508f; val d = 11.2f * sqrt(i.toFloat()); fill("O ${x(q, d)} ${y(q, d)} ${2.6f + d * 0.035f}") } }
    add("Dot spiral") { for (i in 0 until 26) { val f = i / 25f; fill("O ${x(f * 760f, 10f + f * 78f)} ${y(f * 760f, 10f + f * 78f)} ${3f + 8f * f}") } }
    add("Dot arms") { for (k in 0 until 6) for (i in 1..5) { val q = k * 60f + i * 9f; fill("O ${x(q, i * 18f)} ${y(q, i * 18f)} ${11f - i * 1.3f}") } }
    add("Dot rays") { around(12) { for (i in 0 until 4) fill("O 0 ${-32f - i * 18f} ${3.5f + i * 1.7f}") } }
    add("Dot grid disc") { for (j in -4..4) for (i in -4..4) if (i * i + j * j < 19) fill("O ${i * 21f} ${j * 21f} 7") }
    add("Scattered dots disc") { for (i in 0 until 46) { val q = rnd(i) * 360f; val d = sqrt(rnd(i + 60)) * 88f; fill("O ${x(q, d)} ${y(q, d)} ${3f + 7f * rnd(i + 120)}") } }
    add("Bubble ring") { for (i in 0 until 9) { val q = i * 40f; val r = 13f + 9f * rnd(i + 4); line("O ${x(q, 72f)} ${y(q, 72f)} $r", 5f) } }
    add("Pearl ring") { for (i in 0 until 14) { val q = i * 360f / 14f; fill("O ${x(q, 80f)} ${y(q, 80f)} 16", path("O ${x(q, 80f) - 5f} ${y(q, 80f) - 5f} 4")) } }
    add("Soft dot ring") { for (i in 0 until 8) glow(x(i * 45f, 66f), y(i * 45f, 66f), 32f, 1f, 0.15f) }
    add("Orbiting moons") { fill("O 0 0 34"); line("O 0 0 60", 3f, 0.6f); line("O 0 0 88", 3f, 0.6f); fill("O ${x(-40f, 60f)} ${y(-40f, 60f)} 11 O ${x(120f, 88f)} ${y(120f, 88f)} 12 O ${x(200f, 88f)} ${y(200f, 88f)} 7") }
    add("Berry cluster") { fill("O 0 0 27 O 55 0 26 O -55 0 26 O 27 48 26 O -27 48 26 O 27 -48 26 O -27 -48 26", path("O -8 -8 6 O 47 -8 6 O -63 -8 6 O 19 40 6 O -35 40 6 O 19 -56 6 O -35 -56 6")) }

    cat = "Spirals & swirls"
    fun ShapePen.arms(n: Int, r0: Float, r1: Float, turns: Float, wide: Float, a: Float = 1f) { for (i in 0 until n) line(spiral(r0, r1, turns, i * tau / n), wide, a) }
    add("Tight spiral") { arms(1, 2f, 94f, 5f, 8f) }
    add("Loose spiral") { arms(1, 4f, 88f, 1.8f, 16f) }
    add("Bold spiral") { arms(1, 6f, 80f, 2.4f, 21f) }
    add("Double spiral") { arms(2, 6f, 90f, 1.6f, 11f) }
    add("Triple spiral") { arms(3, 6f, 92f, 1f, 11f) }
    add("Five-arm spiral") { arms(5, 10f, 94f, 0.6f, 9f) }
    add("Eight-arm swirl") { arms(8, 14f, 95f, 0.35f, 8f) }
    add("Fine swirl") { arms(18, 26f, 96f, 0.22f, 4f) }
    add("Hypno spiral") { fill("O 0 0 97", lines(spiral(0f, 104f, 3f), 14f)) }
    add("Candy swirl") { for (i in 0 until 8) if (i % 2 == 0) { val s = StringBuilder("M 0 0"); for (k in 0..14) { val r = k * 6.86f; val a = i * 45f + r * 0.7f; s.append(" L ${x(a, r)} ${y(a, r)}") }; for (k in 0..8) { val a = i * 45f + 67f + k * 5.6f; s.append(" ${x(a, 96f)} ${y(a, 96f)}") }; for (k in 14 downTo 0) { val r = k * 6.86f; val a = i * 45f + 45f + r * 0.7f; s.append(" ${x(a, r)} ${y(a, r)}") }; fill("$s Z") }; line("O 0 0 95", 5f) }
    add("Peppermint") { fill("O 0 0 97", *Array(6) { k -> path("M 0 0 Q ${x(k * 60f + 6f, 60f)} ${y(k * 60f + 6f, 60f)} ${x(k * 60f + 40f, 90f)} ${y(k * 60f + 40f, 90f)} L ${x(k * 60f + 66f, 90f)} ${y(k * 60f + 66f, 90f)} Q ${x(k * 60f + 32f, 60f)} ${y(k * 60f + 32f, 60f)} 0 0 Z") }) }
    add("Whirlpool") { for (k in 0 until 4) for (i in 0 until 9) { val f = i / 9f; line(arc(12f + f * 78f, k * 90f + f * 150f, 34f), 11f - 6f * f, 1f - 0.55f * f) } }
    add("Soft swirl") { for (k in 0 until 3) for (i in 0 until 24) { val f = i / 23f; val a = k * 120f + f * 230f; glow(x(a, 8f + 74f * f), y(a, 8f + 74f * f), 20f - 9f * f, 0.7f * (1f - 0.6f * f), 0.2f) } }
    add("Hurricane") { fill("O 0 0 46 O 0 0 17"); for (k in 0..1) fill("M ${x(k * 180f, 40f)} ${y(k * 180f, 40f)} Q ${x(k * 180f + 40f, 82f)} ${y(k * 180f + 40f, 82f)} ${x(k * 180f + 105f, 98f)} ${y(k * 180f + 105f, 98f)} Q ${x(k * 180f + 80f, 58f)} ${y(k * 180f + 80f, 58f)} ${x(k * 180f + 100f, 36f)} ${y(k * 180f + 100f, 36f)} Z") }
    add("Curl") { line(spiral(8f, 60f, 1.5f), 14f); line(arc(60f, 180f, 1f), 14f); line("M -60 0 Q -66 60 0 88", 14f) }
    add("Fading spiral") { val n = 90; for (i in 0 until n) { val f = i / n.toFloat(); val g = (i + 1.3f) / n; line("M ${x(f * 1000f, f * 88f)} ${y(f * 1000f, f * 88f)} L ${x(g * 1000f, g * 88f)} ${y(g * 1000f, g * 88f)}", 11f, 0.1f + 0.9f * f, false) } }
    add("Swelling spiral") { for (i in 0 until 80) { val f = i / 79f; fill("O ${x(f * 800f, 4f + f * 78f)} ${y(f * 800f, 4f + f * 78f)} ${2f + 12f * f}") } }
    add("Square-cut spiral") { for (i in 0 until 5) line(arc(16f + i * 17f, i * 90f, 250f), 9f, 1f, false) }
    add("Turning blades") { around(5) { fill("M 0 0 C 10 -50 50 -80 84 -46 C 50 -50 30 -30 0 0 Z") } }
    add("Three commas") { around(3) { fill("M 0 -12 C -50 -20 -46 -92 8 -90 C 46 -88 50 -44 26 -34 C 30 -58 6 -62 2 -44 C 0 -32 10 -20 0 -12 Z") } }
    add("Round vortex") { fill("O 0 0 97", *Array(7) { k -> path("M ${x(k * 51.4f, 18f)} ${y(k * 51.4f, 18f)} Q ${x(k * 51.4f + 20f, 60f)} ${y(k * 51.4f + 20f, 60f)} ${x(k * 51.4f + 62f, 86f)} ${y(k * 51.4f + 62f, 86f)} Q ${x(k * 51.4f + 36f, 50f)} ${y(k * 51.4f + 36f, 50f)} ${x(k * 51.4f + 18f, 16f)} ${y(k * 51.4f + 18f, 16f)} Z") }) }
    add("Spun wool") { for (i in 0 until 5) at(0f, 0f, 1f, i * 36f) { line("E 0 0 ${94f} ${34f}", 5f) }; line("O 0 0 95", 7f) }
    add("Target swirl") { for (i in 0 until 4) line(arc(26f + i * 22f, i * 70f, 285f), 12f) }
    add("Rolled up") { line(spiral(6f, 62f, 2.2f), 10f); line("M 38 48 Q 10 86 -90 80", 10f) }
    add("Wind circle") { line(arc(86f, -160f, 210f), 9f); line(arc(62f, -60f, 220f), 9f, 0.85f); line(arc(38f, 60f, 220f), 9f, 0.7f); line(arc(14f, 160f, 200f), 9f, 0.55f) }

    cat = "Round bursts"
    fun ShapePen.rays(n: Int, r0: Float, r1: Float, half: Float, tip: Float = 0f, turn: Float = 0f, a: Float = 1f) = around(n, turn) { fill("M -$half -$r0 L -$tip -$r1 $tip -$r1 $half -$r0 Z", a = a) }
    add("Line burst") { rays(16, 42f, 98f, 3.5f, 3.5f) }
    add("Fine line burst") { rays(32, 50f, 98f, 1.6f, 1.6f) }
    add("Round-tip burst") { around(12) { line("M 0 -48 L 0 -88", 11f) } }
    add("Long and short burst") { around(16) { line("M 0 -44 L 0 -${if (it % 2 == 0) 94 else 70}", 7f) } }
    add("Spiky ball") { rays(14, 36f, 100f, 13f); fill("O 0 0 44") }
    add("Sea urchin") { rays(30, 20f, 100f, 4f); fill("O 0 0 34") }
    add("Virus ball") { fill("O 0 0 54"); around(9) { line("M 0 -50 L 0 -78", 7f); fill("O 0 -84 13") } }
    add("Wedge wheel") { for (i in 0 until 8) fill(piece(0f, 96f, i * 45f, 22.5f)) }
    add("Fine wedge wheel") { for (i in 0 until 18) fill(piece(0f, 96f, i * 20f, 10f)) }
    add("Wedges with hub") { for (i in 0 until 10) fill(piece(34f, 97f, i * 36f + 4f, 28f)); fill("O 0 0 24") }
    add("Sun disc") { fill("O 0 0 52"); rays(16, 62f, 98f, 7f) }
    add("Sun with ring") { fill("O 0 0 34"); line("O 0 0 50", 6f); rays(12, 62f, 98f, 9f) }
    add("Wavy sun") { fill("O 0 0 50"); around(8) { fill("M -9 -56 Q -20 -76 -2 -98 Q 0 -78 9 -56 Z") } }
    add("Dandelion") { around(22) { line("M 0 0 L 0 -82", 2.4f, 0.75f); fill("O 0 -88 7") }; fill("O 0 0 12") }
    add("Firework ball") { for (k in 0 until 3) around(10 + k * 6, k * 11f) { fill("O 0 ${-38f - k * 26f} ${4.5f + k}"); line("M 0 ${-26f - k * 26f} L 0 ${-38f - k * 26f}", 2.5f, 0.6f) } }
    add("Spark ball") { around(28) { val l = 60f + 38f * rnd(it + 3); fade("M -2.4 -12 L 0 -$l 2.4 -12 Z", 0f, -12f, 0f, -l, 1f, 0.35f) }; glow(0f, 0f, 30f, 1f, 0.4f) }
    add("Camera iris") { fill("O 0 0 97", *Array(6) { lines("M ${x(it * 60f, 34f)} ${y(it * 60f, 34f)} L ${x(it * 60f + 58f, 99f)} ${y(it * 60f + 58f, 99f)}", 6f, false) }, path("M ${x(0f, 36f)} ${y(0f, 36f)} L ${(1..5).joinToString(" ") { "${x(it * 60f, 36f)} ${y(it * 60f, 36f)}" }} Z")) }
    add("Fan blades") { for (i in 0 until 5) fill("M 0 0 C ${x(i * 72f - 30f, 60f)} ${y(i * 72f - 30f, 60f)} ${x(i * 72f - 14f, 104f)} ${y(i * 72f - 14f, 104f)} ${x(i * 72f + 28f, 94f)} ${y(i * 72f + 28f, 94f)} Q ${x(i * 72f + 24f, 50f)} ${y(i * 72f + 24f, 50f)} 0 0 Z"); erase { fill("O 0 0 15") }; fill("O 0 0 9") }
    add("Petal burst") { around(12) { fill("M 0 -30 C -14 -56 -12 -88 0 -98 C 12 -88 14 -56 0 -30 Z") } }
    add("Drop burst") { around(10) { fill("M 0 -40 L 9 -78 C 12 -100 -12 -100 -9 -78 Z") }; fill("O 0 0 16") }
    add("Arrow burst") { around(8) { line("M 0 -36 L 0 -84 M -11 -72 L 0 -88 11 -72", 7f) } }
    add("Fading burst") { around(18) { fade("M -4 -26 L -7 -98 7 -98 4 -26 Z", 0f, -26f, 0f, -98f, 1f, 0f) } }
    add("Inward burst") { around(20) { fade("M -8 -98 L 0 -34 8 -98 Z", 0f, -98f, 0f, -34f, 1f, 0.3f) } }
    add("Splash crown") { fill(loop(200) { val k = floor(it * 11f).toInt(); val f = it * 11f - k; 56f + (24f + 18f * rnd(k + 5)) * sin(f * 3.1416f).let { v -> v * v * v * v } }); for (i in 0 until 11) if (i % 2 == 0) fill("O ${x((i + 0.5f) * 32.7f, 92f + 2f * rnd(i))} ${y((i + 0.5f) * 32.7f, 92f + 2f * rnd(i))} 5") }
    add("Clock burst") { around(12) { fill("R -${if (it % 3 == 0) 7 else 4} -98 ${if (it % 3 == 0) 7 else 4} -${if (it % 3 == 0) 62 else 76}") }; line("O 0 0 44", 8f) }

    cat = "Round patterns"
    add("Bullseye") { fill("O 0 0 97 O 0 0 77 O 0 0 57 O 0 0 37 O 0 0 17") }
    add("Fine bullseye") { for (i in 0 until 8) line("O 0 0 ${8f + i * 12.4f}", 5.5f) }
    add("Upright stripes disc") { inside(96f) { for (i in -4..4) fill("R ${i * 24f - 6f} -100 ${i * 24f + 6f} 100") } }
    add("Slanted stripes disc") { at(0f, 0f, 1f, 45f) { inside(96f) { for (i in -5..5) fill("R -100 ${i * 20f - 5.5f} 100 ${i * 20f + 5.5f}") } } }
    add("Checkered disc") { inside(96f) { for (j in -4..3) for (i in -4..3) if ((i + j) and 1 == 0) fill("R ${i * 25f} ${j * 25f} ${i * 25f + 25f} ${j * 25f + 25f}") } }
    add("Ring checkers") { for (k in 0 until 4) for (i in 0 until 8) fill(piece(k * 24.2f, (k + 1) * 24.2f, i * 45f + (k and 1) * 22.5f, 22.5f)) }
    add("Net disc") { inside(96f) { for (i in -4..4) { line("M ${i * 23f} -100 L ${i * 23f} 100", 4f); line("M -100 ${i * 23f} L 100 ${i * 23f}", 4f) } }; line("O 0 0 94", 6f) }
    add("Slanted net disc") { at(0f, 0f, 1f, 45f) { inside(94f) { for (i in -5..5) { line("M ${i * 19f} -100 L ${i * 19f} 100", 3.4f); line("M -100 ${i * 19f} L 100 ${i * 19f}", 3.4f) } } }; line("O 0 0 94", 6f) }
    add("Hex disc") { inside(96f) { for (j in -4..4) for (i in -4..4) at(i * 30f + (j and 1) * 15f, j * 26f) { fill("M 0 -15.5 L 13.4 -7.7 13.4 7.7 0 15.5 -13.4 7.7 -13.4 -7.7 Z") } } }
    add("Wave disc") { inside(96f) { for (j in -5..5) line(curve(60) { f -> (f * 210f - 105f) to j * 20f + 6f * sin(f * tau * 3f) }, 7f) } }
    add("Zigzag disc") { inside(96f) { for (j in -5..5) line(StringBuilder("M -105 ${j * 21f}").apply { for (i in 1..14) append(" ${-105 + i * 15} ${j * 21f + (i % 2) * 13f}") }.toString(), 7f) } }
    add("Scale disc") { inside(96f) { for (j in -4..4) for (i in -4..4) line(arc(16f, 0f, 180f, i * 32f + (j and 1) * 16f, j * 16f), 4f) }; line("O 0 0 94", 5f) }
    add("Brick disc") { inside(96f) { for (j in -5..4) for (i in -4..4) fill("R ${i * 44f + (j and 1) * 22f - 19.5f} ${j * 21f + 2.5f} ${i * 44f + (j and 1) * 22f + 19.5f} ${j * 21f + 18.5f}") } }
    add("Half lines disc") { inside(96f) { for (i in 0 until 9) { val y0 = -92f + i * 21f; fill("R -100 $y0 100 ${y0 + 3f + i * 1.7f}") } } }
    add("Retro sun") { fill("O 0 0 96", *Array(5) { path("R -100 ${4f + it * 19f} 100 ${7f + it * 21f}") }) }
    add("Mandala wheel") { line("O 0 0 94", 5f); around(8) { line("M 0 -26 C -30 -48 -20 -80 0 -92 C 20 -80 30 -48 0 -26 Z", 5f); fill("O 0 -60 7") }; line("O 0 0 26", 5f); fill("O 0 0 9") }
    add("Rosette") { around(6) { line("O 0 -46 46", 5f) }; line("O 0 0 93", 5f) }
    add("Petal window") { fill("O 0 0 97", *Array(6) { path("M ${x(it * 60f, 16f)} ${y(it * 60f, 16f)} Q ${x(it * 60f - 34f, 56f)} ${y(it * 60f - 34f, 56f)} ${x(it * 60f, 84f)} ${y(it * 60f, 84f)} Q ${x(it * 60f + 34f, 56f)} ${y(it * 60f + 34f, 56f)} ${x(it * 60f, 16f)} ${y(it * 60f, 16f)} Z") }) }
    add("Star window") { fill("O 0 0 97", path("M 0 -74 L 17 -24 70 -23 28 9 43 60 0 30 -43 60 -28 9 -70 -23 -17 -24 Z")) }
    add("Heart window") { fill("O 0 0 97", path("M 0 62 C -98 -4 -54 -70 0 -22 C 54 -70 98 -4 0 62 Z")) }
    add("Maze disc") { line(arc(92f, 20f, 320f), 8f); line(arc(70f, 200f, 310f), 8f); line(arc(48f, 60f, 300f), 8f); line(arc(26f, 240f, 280f), 8f); line("M ${x(200f, 70f)} ${y(200f, 70f)} L ${x(200f, 92f)} ${y(200f, 92f)} M ${x(60f, 48f)} ${y(60f, 48f)} L ${x(60f, 70f)} ${y(60f, 70f)} M ${x(240f, 26f)} ${y(240f, 26f)} L ${x(240f, 48f)} ${y(240f, 48f)}", 8f) }
    add("Contour disc") { for (i in 0 until 6) line(loop { (16f + i * 14.5f) * (1f + 0.11f * sin(it * tau * 3f + i * 0.35f) + 0.05f * sin(it * tau * 5f + 1f)) }, 4.5f) }
    add("Cracked disc") { fill("O 0 0 96", lines("M 6 -8 L -18 -40 -10 -62 -30 -100 M 6 -8 L 34 -18 52 -46 92 -50 M 6 -8 L 22 28 12 52 34 98 M 6 -8 L -30 14 -56 10 -98 38 M 22 28 L 60 40 86 62 M -18 -40 L -60 -46 -86 -66", 6f, false)) }
    add("Woven disc") { inside(96f) { for (j in -4..4) for (i in -4..4) at(i * 24f, j * 24f) { if ((i + j) and 1 == 0) fill("B -14 -8 14 8 3") else fill("B -8 -14 8 14 3", a = 0.65f) } } }
    add("Microchip disc") { line("O 0 0 92", 6f); fill("B -26 -26 26 26 5 B -14 -14 14 14 3"); around(4) { for (k in -1..1) { line("M ${k * 16} -28 L ${k * 16} -${if (k == 0) 74 else 52}", 5f); fill("O ${k * 16} -${if (k == 0) 74 else 54} 7") } } }

    cat = "Balls & buttons"
    add("Shiny ball") { fill("O 0 0 96"); erase { inside(96f) { fade("O 0 0 97", -20f, -30f, 70f, 80f, 0f, 0.75f) } }; glow(-34f, -38f, 30f, 1f, 0.4f) }
    add("Glass ball") { fill("O 0 0 94", a = 0.22f); line("O 0 0 91", 6f, 0.9f); fill("E -30 -46 30 18", a = 0.85f); line(arc(70f, 20f, 70f), 8f, 0.6f) }
    add("Soap bubble") { line("O 0 0 93", 4f, 0.8f); line(arc(76f, 190f, 60f), 9f); line(arc(76f, 262f, 14f), 9f); line(arc(76f, 20f, 40f), 6f, 0.6f) }
    add("Planet with bands") { fill("O 0 0 96", *listOf(-58f to 10f, -26f to 7f, 8f to 14f, 48f to 8f).map { (y, w) -> path("M -100 ${y - w / 2} Q 0 ${y + 10} 100 ${y - w / 2} L 100 ${y + w / 2} Q 0 ${y + 14 + w} -100 ${y + w / 2} Z") }.toTypedArray()) }
    add("Cratered moon") { fill("O 0 0 96", path("O -36 -34 20 O 34 -10 14 O -20 36 16 O 30 50 11 O 12 -58 9 O -62 10 8")) }
    add("Globe") { line("O 0 0 91", 8f); line("E 0 0 40 91 M -91 0 L 91 0 M 0 -91 L 0 91", 6f); line("M -78 -46 Q 0 -26 78 -46 M -78 46 Q 0 26 78 46", 6f) }
    add("Football") { fill("O 0 0 96", path("M 0 -34 L 32 -10 20 28 -20 28 -32 -10 Z"), lines("M 0 -34 L 0 -70 M 32 -10 L 66 -24 M 20 28 L 42 58 M -20 28 L -42 58 M -32 -10 L -66 -24", 6f), path("M -22 -98 L 22 -98 0 -68 Z M 98 -44 L 98 6 66 -24 Z M 72 70 L 36 94 42 58 Z M -72 70 L -36 94 -42 58 Z M -98 -44 L -98 6 -66 -24 Z")) }
    add("Basketball") { fill("O 0 0 96", lines("M -100 0 L 100 0 M 0 -100 L 0 100 M -74 -72 Q -20 0 -74 72 M 74 -72 Q 20 0 74 72", 7f)) }
    add("Tennis ball") { fill("O 0 0 96", lines("M -62 -84 Q 0 0 -62 84 M 62 -84 Q 0 0 62 84", 9f)) }
    add("Baseball") { fill("O 0 0 96", lines("M -56 -84 Q -14 0 -56 84 M 56 -84 Q 14 0 56 84", 5f), lines("M -52 -44 L -28 -50 M -46 -16 L -22 -18 M -46 16 L -22 18 M -52 44 L -28 50 M 52 -44 L 28 -50 M 46 -16 L 22 -18 M 46 16 L 22 18 M 52 44 L 28 50", 5f)) }
    add("Volleyball") { fill("O 0 0 96", *Array(3) { k -> Path(lines("M 0 0 Q 26 -56 -14 -98 M 22 -30 Q 58 -54 62 -80 M 12 -12 Q 60 -20 92 -34", 6f)).apply { transform(android.graphics.Matrix().apply { setRotate(k * 120f) }) } }) }
    add("Beach ball") { fill("O 0 0 96", *Array(3) { k -> path("M 6 -10 Q ${x(k * 120f, 60f)} ${y(k * 120f, 60f)} ${x(k * 120f + 12f, 90f)} ${y(k * 120f + 12f, 90f)} L ${x(k * 120f + 58f, 90f)} ${y(k * 120f + 58f, 90f)} Q ${x(k * 120f + 54f, 46f)} ${y(k * 120f + 54f, 46f)} 6 -10 Z") }) }
    add("Eight ball") { fill("O 0 0 96", path("O 0 -16 42")); fill("O 0 -31 15 O 0 -31 6"); fill("O 0 -1 18 O 0 -1 8") }
    add("Bowling ball") { fill("O 0 0 96", path("O -12 -50 10 O 20 -48 10 O 8 -18 12")) }
    add("Disco ball") { inside(96f) { for (j in -4..4) { val y0 = j * 21f; for (i in -5..5) { val q0 = sin(i * 0.3f - 0.13f) * 96f; val q1 = sin(i * 0.3f + 0.13f) * 96f; val k = sqrt(maxOf(0f, 1f - (y0 / 100f) * (y0 / 100f))); fill("R ${q0 * k} ${y0 - 8.5f} ${q1 * k} ${y0 + 8.5f}", a = 0.35f + 0.65f * rnd(i * 7 + j * 31 + 200)) } } }; line("O 0 0 95", 3f, 0.6f) }
    add("Button two holes") { fill("O 0 0 96 O 0 0 78 O 0 0 70 O -20 0 11 O 20 0 11") }
    add("Button four holes") { fill("O 0 0 96 O 0 0 78 O 0 0 70 O -20 -20 10 O 20 -20 10 O -20 20 10 O 20 20 10") }
    add("Vinyl record") { fill("O 0 0 97 O 0 0 34"); erase { for (r in listOf(86f, 76f, 66f, 56f, 46f)) line("O 0 0 $r", 2.4f) }; fill("O 0 0 28 O 0 0 6") }
    add("Compact disc") { fill("O 0 0 97 O 0 0 30", a = 0.55f); fill(piece(31f, 96f, -70f, 32f)); fill(piece(31f, 96f, 110f, 32f)); fill("O 0 0 25 O 0 0 12") }
    add("Clock face") { line("O 0 0 90", 10f); around(12) { fill("O 0 -72 ${if (it % 3 == 0) 6 else 3}") }; line("M 0 0 L 0 -52 M 0 0 L 34 20", 10f) }
    add("Gauge") { line(arc(82f, 135f, 270f), 13f, 0.55f); line(arc(82f, 135f, 170f), 13f); line("M 0 0 L ${x(305f, 56f)} ${y(305f, 56f)}", 10f); fill("O 0 0 14") }
    add("Steering wheel") { line("O 0 0 84", 20f); fill("O 0 0 24"); line("M -80 -6 L -20 0 M 80 -6 L 20 0 M 0 20 L 0 80", 16f) }
    add("Wagon wheel") { line("O 0 0 86", 14f); around(8) { line("M 0 0 L 0 -82", 8f) }; fill("O 0 0 20 O 0 0 8") }
    add("Play button") { fill("O 0 0 96", path("M -28 -48 L 54 0 -28 48 Z")) }
    add("Eyeball") { fill("O 0 0 96", path("O 14 0 50 M 0 0 Z")); fill("O 14 0 42 O 14 0 22"); fill("O 26 -16 10") }

    check(out.size == 200) { "${out.size} round shapes" }
    return out
}
