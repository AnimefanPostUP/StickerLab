package com.subspace.stickerlab.anim

import android.graphics.BlendMode
import android.graphics.LinearGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

/**
 * The second hundred of [TrailTextures]: the same rules (never reorder or remove one). Drawn with a [ShapePen] in pixels of the
 * picture. All but the [TrailTextures.WHOLE] categories repeat without a seam.
 */
internal fun moreTrailTextures(): List<TrailTextures.Def> {
    val out = ArrayList<TrailTextures.Def>()
    var cat = ""
    val w = TrailTextures.W.toFloat(); val h = TrailTextures.H.toFloat(); val mid = h / 2f
    val tau = 2f * PI.toFloat()
    fun rnd(i: Int): Float { val s = sin(i * 12.9898f + 1.3f) * 43758.547f; return s - floor(s) }
    fun add(name: String, draw: ShapePen.() -> Unit) { out += TrailTextures.Def(name, cat) { c, p -> ShapePen(c, p, 100f).draw() } }
    /** Everything drawn so far fades from [a0] at the head to [a1] at the end. */
    fun ShapePen.tail(a0: Float = 1f, a1: Float = 0f) {
        fun a(v: Float) = (v * 255f).toInt() shl 24
        p.shader = LinearGradient(0f, 0f, w, 0f, a(a0), a(a1), Shader.TileMode.CLAMP); p.blendMode = BlendMode.DST_IN
        c.drawRect(0f, 0f, w, h, p); p.shader = null; p.blendMode = null; p.color = -1
    }
    /** A ribbon around [y] (0..1 along the trail), [half] wide to each side. */
    fun band(n: Int = 64, y: (Float) -> Float, half: (Float) -> Float): String = StringBuilder("M").apply {
        for (i in 0..n) { val f = i / n.toFloat(); append(" ${f * w} ${y(f) - half(f)}") }
        for (i in n downTo 0) { val f = i / n.toFloat(); append(" ${f * w} ${y(f) + half(f)}") }
        append(" Z")
    }.toString()
    fun ShapePen.wave(waves: Float, amp: Float, wide: Float, phase: Float = 0f, a: Float = 1f, y: Float = mid) = line(curve(96) { f -> (f * (w + 8f) - 4f).let { x -> x to y + amp * sin(tau * (waves * x / w + phase)) } }, wide, a)
    /** [f] at the middles of [n] equal pieces, and once more past each end (for what reaches over the seam). */
    fun ShapePen.each(n: Int, f: ShapePen.(Int) -> Unit) { for (i in -1..n) { c.save(); c.translate((i + 0.5f) * w / n, mid); f(Math.floorMod(i, n)); c.restore() } }
    /** Particle shapes one after the other, [r] big. */
    fun stamps(name: String, n: Int, r: Float, turn: (Int) -> Float = { 0f }, a: (Int) -> Float = { 1f }, of: String = name, dy: (Int) -> Float = { 0f }) = add(name) {
        val id = ParticleShapes.FIRST + ParticleShapes.names.indexOf(of).also { require(it >= 0) { of } }
        val (ex, ey) = ParticleShapes.extents(id)
        each(n) { i ->
            c.translate(0f, dy(i)); c.rotate(turn(i))
            val l = if (a(i) < 1f) c.saveLayerAlpha(null, (a(i) * 255f).toInt()) else -1
            ParticleShapes.draw(c, id, r / maxOf(ex, ey), p)
            if (l >= 0) c.restoreToCount(l)
        }
    }

    cat = "Lines"
    add("Hairline") { fill("R 0 14.8 $w 17.2") }
    add("Comet") { fade(band(y = { mid }, half = { 13f * (1f - it) * (1f - it) + 0.4f }), 0f, 0f, w, 0f, 1f, 0.1f) }
    add("Teardrop") { fill("M 14 2 C 40 2 70 13 128 16 C 70 19 40 30 14 30 C -4 30 -4 2 14 2 Z") }
    add("Spindle") { fill(band(y = { mid }, half = { 13f * sin(it * PI.toFloat()) + 0.3f })) }
    add("Swelling line") { fill(band(y = { mid }, half = { 2f + 12f * it })) }
    add("Core and halo") { fade("R 0 0 $w 16", 0f, 0f, 0f, 16f, 0f, 0.4f); fade("R 0 16 $w 32", 0f, 16f, 0f, 32f, 0.4f, 0f); fill("R 0 13 $w 19") }
    add("Hollow line") { fill("R 0 5 $w 9 R 0 23 $w 27") }
    add("Bright edges") { fill("R 0 4 $w 28", a = 0.3f); fill("R 0 4 $w 7 R 0 25 $w 28") }
    add("Racing stripes") { fill("R 0 5 $w 17 R 0 20 $w 23 R 0 25.5 $w 27") }
    add("Speed lines") { for ((i, y) in listOf(4f, 9f, 14f, 19f, 24f, 28f).withIndex()) { val l = w * (0.45f + 0.55f * rnd(i + 3)); fade("M 0 ${y - 1.8f} L $l $y 0 ${y + 1.8f} Z", 0f, 0f, l, 0f, 1f, 0.2f) } }
    add("Fork") { line("M 0 16 L 40 16 Q 70 15 126 4 M 40 16 Q 70 17 126 28", 4.5f) }
    add("Three tails") { for ((y, a) in listOf(4f to 0.8f, 16f to 1f, 28f to 0.8f)) fade("M 0 11 Q 40 ${(y + 16f) / 2f} $w $y Q 40 ${(y + 16f) / 2f} 0 21 Z", 0f, 0f, w, 0f, a, 0.15f) }
    add("Soft fade") { fade("R 0 0 $w 16", 0f, 0f, 0f, 16f, 0f, 1f); fade("R 0 16 $w 32", 0f, 16f, 0f, 32f, 1f, 0f); tail() }
    add("Stepped tail") { for (i in 0 until 6) { val hh = 14f - i * 2.3f; fill("R ${i * 21.4f} ${mid - hh} ${(i + 1) * 21.4f} ${mid + hh}", a = 1f - i * 0.12f) } }

    cat = "Dashes & dots"
    add("Fine dashes") { each(10) { fill("R -4 -2 4 2") } }
    add("Long dashes") { each(2) { fill("B -25 -4 25 4 4") } }
    add("Morse") { for ((x, l) in listOf(4 to 18, 30 to 5, 43 to 5, 56 to 18, 82 to 18, 108 to 5)) fill("B $x 12 ${x + l} 20 2.5") }
    add("Small dots") { each(16) { fill("O 0 0 2.2") } }
    add("Two rows of dots") { each(8) { fill("O 0 -8 4 O 0 8 4") } }
    add("Staggered dots") { each(8) { fill("O 0 ${if (it % 2 == 0) -7 else 7} 4.5") } }
    add("Big and small dots") { each(4) { fill("O -8 0 10 O 10 0 4") } }
    add("Rings") { each(5) { fill("O 0 0 11 O 0 0 7") } }
    add("Shrinking dots") { for (i in 0 until 7) fill("O ${12f + i * 17.5f} 16 ${11f - i * 1.45f}") }
    add("Square dots") { each(8) { fill("R -5 -5 5 5") } }
    add("Slanted dashes") { each(8) { fill("M -7 7 L -1 -7 7 -7 1 7 Z") } }
    add("Pills across") { each(8) { fill("B -4 -13 4 13 4") } }
    add("Ruler") { fill("R 0 26 $w 29"); each(16) { fill("R -1.5 ${if (it % 4 == 0) -12 else 0} 1.5 11") } }
    add("Bar code") { var x = 0f; var i = 0; while (x < 124f) { val b = 1.5f + rnd(i) * 5f; fill("R $x 3 ${min(x + b, 126f)} 29"); x += b + 2f + rnd(i + 50) * 4f; i++ } }

    cat = "Patterns"
    add("Fine wave") { wave(6f, 6f, 3.5f) }
    add("Big wave") { wave(2f, 10f, 6f) }
    add("Triple wave") { for (k in 0 until 3) wave(3f, 5f, 2.6f, y = 7f + k * 9f) }
    add("Braid") { for (k in 0 until 3) wave(2f, 9f, 4.5f, k / 3f, 1f - k * 0.2f) }
    add("Helix") { wave(2f, 11f, 3.6f); wave(2f, 11f, 3.6f, 0.5f, 0.75f); for (i in 0 until 16) { val x = (i + 0.5f) * 8f; val y = 11f * sin(tau * 2f * x / w); line("M $x ${mid - y} L $x ${mid + y}", 1.8f, 0.6f) } }
    add("Square wave") { each(4) { line("M -16 9 L -8 9 -8 -9 8 -9 8 9 16 9", 4f) } }
    add("Saw teeth") { each(8) { fill("M -8 12 L 8 12 8 -12 Z") } }
    add("Triangles") { each(6) { fill("M -9 11 L 0 -12 9 11 Z") } }
    add("Bunting") { fill("R 0 3 $w 6"); each(6) { fill("M -9 -10 L 9 -10 0 13 Z") } }
    add("Loops") { line(curve(160) { f -> val a = tau * (f * 6f - 0.25f); (f * 192f - 32f - 13f * sin(a)) to mid - 10f * cos(a) }, 3f) }
    add("Cross stitch") { each(6) { line("M -7 -7 L 7 7 M 7 -7 L -7 7", 4f) } }
    add("Stitches") { fill("R 0 6 $w 26", a = 0.35f); each(8) { fill("B -5 -8.5 5 -5.5 1.5 B -5 5.5 5 8.5 1.5") } }
    add("Zipper") { each(8) { fill("B -7 -12 0 3 1.5 B 1 -3 8 12 1.5") } }
    add("Ladder") { fill("R 0 3 $w 6.5 R 0 25.5 $w 29"); each(8) { fill("R -1.8 -10 1.8 10") } }
    add("Railway") { each(10) { fill("R -2.5 -15 2.5 15", a = 0.6f) }; fill("R 0 6 $w 10 R 0 22 $w 26") }
    add("Checkers") { for (y in 0 until 4) for (x in 0 until 16) if ((x + y) % 2 == 0) fill("R ${x * 8} ${y * 8} ${x * 8 + 8} ${y * 8 + 8}") }
    add("Scales") { for (row in 2 downTo 0) each(8) { line("M ${-8 + (row % 2) * 8} ${-12 + row * 9} Q ${(row % 2) * 8} ${4 + row * 9} ${8 + (row % 2) * 8} ${-12 + row * 9}", 2.4f) } }
    add("Fishbone") { fill("R 0 14.5 $w 17.5"); each(8) { line("M -6 0 L 5 -12 M -6 0 L 5 12", 3f) } }
    add("Tyre track") { each(8) { fill("M -7 -14 L 1 -14 7 -2 -1 -2 Z M -7 14 L 1 14 7 2 -1 2 Z") } }
    add("Film strip") { fill("R 0 1 $w 31", path("R 0 0 0.1 0.1").apply { for (i in 0 until 8) { addPath(path("B ${i * 16 + 4} 3.5 ${i * 16 + 12} 8 1 B ${i * 16 + 4} 24 ${i * 16 + 12} 28.5 1")) }; for (i in 0 until 4) addPath(path("R ${i * 32 + 2} 11 ${i * 32 + 30} 21")) }) }

    cat = "Energy & fire"
    fun ShapePen.jag(seed: Int, n: Int, amp: Float, wide: Float, a: Float = 1f, end: Float = 0f) = line(StringBuilder("M 0 16").apply { for (i in 1..n) append(" ${i * w / n} ${mid + (rnd(seed + i) * 2f - 1f) * amp * (0.4f + 0.6f * i / n) + end * i / n}") }.toString(), wide, a)
    add("Lightning") { jag(11, 9, 11f, 7f, 0.3f); jag(11, 9, 11f, 3f) }
    add("Forked lightning") { jag(31, 8, 8f, 3.4f, end = -4f); line("M 48 14 L 62 22 78 20 92 28 110 26", 2.2f, 0.85f); line("M 80 10 L 94 5 108 8 122 3", 1.8f, 0.7f); tail(1f, 0.4f) }
    add("Static") { for (k in 0 until 3) jag(50 + k * 20, 22, 12f, 1.6f, 0.9f - k * 0.2f) }
    add("Laser") { fade("R 0 2 $w 16", 0f, 2f, 0f, 16f, 0f, 0.6f); fade("R 0 16 $w 30", 0f, 16f, 0f, 30f, 0.6f, 0f); fill("R 0 12 $w 20"); glow(8f, mid, 16f, 1f, 0.3f) }
    add("Pulse beam") { for (i in 0 until 5) { glow(12f + i * 26f, mid, 15f - i, 0.9f, 0.15f) }; fill("R 0 14 $w 18", a = 0.8f); tail(1f, 0.3f) }
    add("Heartbeat") { line("M 0 16 L 30 16 36 11 42 16 48 16 53 24 60 2 68 30 74 16 82 16 90 10 98 16 $w 16", 2.8f) }
    add("Flame tongues") { for (k in 0 until 3) { val y = 6f + k * 10f; fade("M 0 ${y - 6} C 40 ${y - 9} 50 ${y + 7} ${90 + k % 2 * 30} ${y - 3} C 60 ${y + 9} 40 ${y + 2} 0 ${y + 6} Z", 0f, 0f, 120f, 0f, 1f, 0.1f) } }
    add("Fire comet") { fade("M 0 2 C 30 0 40 10 66 4 C 58 10 90 8 124 12 C 90 14 100 18 116 22 C 80 18 70 22 78 28 C 50 22 30 32 0 30 Z", 0f, 0f, w, 0f, 1f, 0.15f); glow(6f, mid, 15f, 1f, 0.5f) }
    add("Embers") { for (i in 0 until 26) { val f = rnd(i + 5); glow(f * f * w, mid + (rnd(i + 70) - 0.5f) * (8f + 24f * f), 2.2f + 3f * rnd(i + 90) * (1.2f - f), 1f, 0.4f) } }
    add("Wispy smoke") { for (k in 0 until 3) for (i in 0 until 40) { val f = i / 39f; glow(f * w, mid + sin(tau * (f * 1.3f + k * 0.33f)) * (2f + 9f * f), 2f + 4.5f * f, 0.45f * (1f - 0.8f * f)) } }
    add("Thick smoke") { for (i in 0 until 26) { val f = i / 25f; glow(6f + f * 114f, mid + (rnd(i + 21) - 0.5f) * 14f * (0.4f + f), 6f + 4f * rnd(i + 44) + 2f * f, 0.75f * (1f - 0.75f * f), 0.25f) } }
    add("Aurora") { for (i in 0 until 64) { val x = i * 2f; val y = 24f + 5f * sin(i * 0.17f); val l = 13f + 8f * sin(i * 0.41f); fade("R $x ${y - l} ${x + 2f} $y", 0f, y - l, 0f, y, 0f, 0.55f + 0.4f * rnd(i)) } }
    add("Warp") { for (i in 0 until 18) { val y = 1.5f + rnd(i + 8) * 29f; val x = rnd(i + 80) * 60f; val l = 25f + rnd(i + 33) * 60f; fade("M $x ${y - 1f} L ${x + l} $y $x ${y + 1f} Z", x, 0f, x + l, 0f, 1f, 0f) } }
    add("Rings of force") { for (i in 0 until 6) line("E ${8 + i * 21} 16 ${3.5f + i * 0.4f} ${14f - i * 1.7f}", 2.6f - i * 0.2f, 1f - i * 0.12f) }
    add("Vapor") { for (y in listOf(9f, 23f)) for (i in 0 until 30) { val f = i / 29f; glow(f * w, y + (rnd(i + y.toInt()) - 0.5f) * 5f * f, 3f + 5f * f, 0.6f * (1f - 0.8f * f), 0.2f) } }
    add("Glitter stream") { for (i in 0 until 30) { val f = rnd(i + 2); at(f * w, mid + (rnd(i + 61) - 0.5f) * (6f + 24f * f), 0.018f + 0.045f * rnd(i + 17) * (1.3f - f)) { fill("M 0 -100 Q 8 -8 100 0 Q 8 8 0 100 Q -8 8 -100 0 Q -8 -8 0 -100 Z") } } }

    cat = "Brushes"
    /** Bristles: many thin lines side by side, each with its own start, end and strength. */
    fun ShapePen.bristles(n: Int, seed: Int, wide: Float, dry: Float, y0: (Float) -> Float = { mid }, half: (Float) -> Float) {
        for (i in 0 until n) {
            val q = (i + 0.5f) / n * 2f - 1f; val end = 1f - dry * rnd(seed + i); val start = 0.04f * rnd(seed + i + 40)
            line(curve(24) { f -> val g = start + (end - start) * f; g * w to y0(g) + q * half(g) }, wide, 0.55f + 0.45f * rnd(seed + i + 80))
        }
    }
    add("Dry brush") { bristles(13, 1, 1.7f, 0.55f) { 13f } }
    add("Wet brush") { fill("M 2 10 C 10 2 40 5 70 4 C 95 3 110 8 126 13 C 128 16 122 20 104 21 C 104 27 80 25 60 27 C 30 30 8 30 2 22 Z") }
    add("Calligraphy") { fill(band(y = { mid + 6f * sin(tau * it) }, half = { 1.2f + 6.5f * abs(sin(tau * it * 0.75f + 0.6f)) })) }
    add("Ink stroke") { fill(band(y = { mid + 2f * sin(it * 5f) }, half = { (11f * (1f - it) + 1f) * (0.9f + 0.1f * sin(it * 40f)) })); fill("O 112 9 2 O 121 21 1.5 O 98 25 1.2") }
    add("Marker") { fill("M 1 5 L 124 3 127 27 3 29 Z", a = 0.75f); fill("M 1 5 L 124 3 124 8 1 10 Z M 3 25 L 126 23 127 27 3 29 Z", a = 0.6f) }
    add("Chalk") { for (i in 0 until 520) { val y = rnd(i + 900) * 2f - 1f; val e = 1f - abs(y); if (rnd(i + 3000) < 0.35f + e) fill("O ${rnd(i) * w} ${mid + y * 10f} ${0.6f + rnd(i + 1500) * 1.1f}") } }
    add("Crayon") { for (k in 0 until 5) jag(300 + k * 40, 30, 3.5f, 3f, 0.6f); for (i in 0 until 70) { p.blendMode = BlendMode.DST_OUT; fill("O ${rnd(i + 11) * w} ${mid + (rnd(i + 222) - 0.5f) * 12f} ${0.5f + rnd(i + 7)}"); p.blendMode = null } }
    add("Spray paint") { for (i in 0 until 420) { val y = (rnd(i + 5) + rnd(i + 605) + rnd(i + 1205)) / 1.5f - 1f; fill("O ${rnd(i + 77) * w} ${mid + y * 16f} ${0.5f + rnd(i + 1801) * 0.9f}", a = 0.9f) } }
    add("Watercolor") { fill("M 0 8 C 30 2 60 6 90 4 C 110 3 124 8 127 15 C 124 25 100 24 80 27 C 50 30 20 28 0 25 Z", a = 0.4f); line("M 0 8 C 30 2 60 6 90 4 C 110 3 124 8 127 15 C 124 25 100 24 80 27 C 50 30 20 28 0 25", 2f, 0.5f); for (i in 0 until 7) glow(rnd(i + 3) * w, 8f + rnd(i + 30) * 16f, 9f, 0.35f) }
    add("Swoosh") { fill("M 0 20 C 40 32 90 26 127 3 C 90 18 40 20 0 10 Z") }
    add("Split brush") { bristles(5, 21, 2.8f, 0.3f, half = { 4f + 9f * it }) }
    add("Dripping paint") { fill("M 0 2 L $w 2 L $w 12 Q 122 15 118 12 L 116 12 L 116 22 Q 112 27 108 22 L 108 12 Q 100 16 92 12 L 92 27 Q 87 33 82 27 L 82 12 Q 72 17 62 12 L 62 19 Q 58 24 54 19 L 54 12 Q 44 16 36 12 L 36 25 Q 30 32 25 25 L 25 12 Q 12 17 0 12 Z") }

    cat = "Shapes along"
    stamps("Paw prints", 5, 9f, { -90f }, of = "Paw", dy = { if (it % 2 == 0) -6f else 6f })
    stamps("Music notes", 4, 13f, { if (it % 2 == 0) -10f else 10f }, of = "Music note")
    stamps("Leaves", 5, 13f, { if (it % 2 == 0) -35f else 35f }, of = "Leaf")
    stamps("Butterflies", 4, 13f, { if (it % 2 == 0) -20f else 20f }, of = "Butterfly")
    stamps("Feathers", 4, 14f, { 90f }, of = "Feather")
    stamps("Flowers", 5, 12f, { it * 25f }, of = "Flower 5")
    stamps("Daisies", 5, 12f, { it * 17f }, of = "Daisy")
    stamps("Cherry blossoms", 5, 12f, { it * 31f }, of = "Cherry blossom")
    stamps("Clovers", 5, 12f, { it * 40f }, of = "Four-leaf")
    stamps("Crowns", 4, 13f, of = "Crown")
    stamps("Gems", 5, 12f, of = "Gem")
    stamps("Skulls", 5, 13f, of = "Skull")
    stamps("Smileys", 5, 12f, of = "Smiley")
    stamps("Paper planes", 4, 13f, { 180f }, of = "Paper plane")
    stamps("Swords", 3, 15f, { 90f }, of = "Sword")
    stamps("Keys", 3, 15f, of = "Key")
    stamps("Swimming fish", 4, 14f, of = "Fish", dy = { if (it % 2 == 0) -3f else 3f })
    stamps("Bees", 4, 13f, { if (it % 2 == 0) -12f else 12f }, of = "Bee")
    stamps("Snow crystals", 5, 12f, { it * 13f }, of = "Asterisk")
    stamps("Four-point stars", 5, 13f, { 0f }, of = "Star 4", a = { if (it % 2 == 0) 1f else 0.6f })
    stamps("Gears", 5, 12f, { it * 22f }, of = "Gear 8")
    stamps("Moons", 5, 12f, of = "Crescent")
    stamps("Hexagons", 5, 13f, of = "Hex ring")
    stamps("Bows", 4, 14f, of = "Bow")

    check(out.size == 100) { "${out.size} trails" }
    return out
}
