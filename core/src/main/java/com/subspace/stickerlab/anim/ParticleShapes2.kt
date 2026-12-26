package com.subspace.stickerlab.anim

import kotlin.math.cos
import kotlin.math.sin

/** The second hundred of [ParticleShapes]: the same rules (never reorder or remove one). Drawn with a [ShapePen], 100 units = the radius. */
internal fun moreParticleShapes(): List<ParticleShapes.Def> {
    val out = ArrayList<ParticleShapes.Def>()
    var cat = ""
    fun add(name: String, ex: Float = 1.1f, ey: Float = 1.1f, draw: ShapePen.() -> Unit) { out += ParticleShapes.Def(name, cat, ex, ey) { c, p, r -> ShapePen(c, p, r).draw() } }
    fun pol(deg: Float, r: Float): String { val a = Math.toRadians(deg.toDouble()); return "${(cos(a) * r).toFloat()} ${(sin(a) * r).toFloat()}" }

    cat = "Animals"
    add("Cat face") { fill(both("M 0 -50 L 30 -52 L 74 -96 L 84 -10 C 88 50 50 84 0 84 Z"), path("E -34 -2 10 16 E 34 -2 10 16"), path("M -10 28 L 10 28 L 0 40 Z"), lines("M 0 42 Q -12 58 -24 48 M 0 42 Q 12 58 24 48", 6f), lines("M 46 30 L 100 22 M 46 42 L 100 48 M -46 30 L -100 22 M -46 42 L -100 48", 5f)) }
    add("Rabbit", 0.9f, 1.15f) { fill(both("M 0 -20 L 12 -24 C 6 -70 14 -112 32 -112 C 54 -112 52 -60 42 -20 C 74 0 80 92 0 98 Z"), path("O -26 26 9 O 26 26 9 E 0 46 8 6"), lines("M 0 52 L 0 64 M 0 64 Q -10 74 -18 66 M 0 64 Q 10 74 18 66", 5f), lines("M 30 -92 L 29 -40 M -30 -92 L -29 -40", 8f)) }
    add("Bear face") { fill(both("M 0 -72 L 40 -66 C 44 -100 104 -90 92 -44 C 90 -34 84 -28 78 -26 C 110 50 50 92 0 92 Z"), path("O -34 -10 10 O 34 -10 10"), path("E 0 38 36 30 E 0 24 14 10"), lines("M 0 36 L 0 52", 6f)) }
    add("Frog face", 1.15f, 1f) { fill(both("M 0 -44 L 26 -48 C 26 -94 90 -94 88 -40 C 130 10 100 84 0 84 Z"), path("O -56 -50 20 O 56 -50 20 O -56 -50 10 O 56 -50 10"), lines("M -66 24 Q 0 78 66 24", 9f)) }
    add("Duck") { fill("M -96 -46 L -66 -60 C -60 -102 0 -100 2 -52 C 2 -30 -10 -24 -6 -14 C 30 0 60 -10 98 -34 C 104 30 66 84 -4 82 C -80 80 -84 10 -52 -20 C -62 -26 -66 -34 -68 -40 Z", path("O -36 -58 8"), lines("M -10 24 C 10 50 46 40 60 14", 7f)) }
    add("Snail", 1.15f, 0.9f) { fill("M -104 74 L 60 74 C 110 70 108 20 100 -14 C 96 -30 78 -26 80 -8 C 84 24 70 34 52 34 L -30 44 Z"); fill("O -14 -4 64", lines(spiral(6f, 52f, 2f).replace("M", "M"), 9f).apply { offset(-14f * unit, -4f * unit) }); line("M 96 -24 L 108 -52 M 84 -24 L 80 -54", 7f); fill("O 108 -54 7 O 80 -56 7") }
    add("Turtle") { fill("E 78 -2 26 20", path("O 86 -8 5")); at(46f, 50f, 1f, 40f) { fill("E 0 0 30 13") }; at(46f, -50f, 1f, -40f) { fill("E 0 0 30 13") }; at(-46f, 50f, 1f, 140f) { fill("E 0 0 26 12") }; at(-46f, -50f, 1f, -140f) { fill("E 0 0 26 12") }; fill("M -64 -9 L -98 0 L -64 9 Z"); fill("E 0 0 64 52", lines("M -28 0 L -14 -24 L 14 -24 L 28 0 L 14 24 L -14 24 Z M 28 0 L 60 0 M -28 0 L -60 0 M 14 -24 L 28 -46 M -14 -24 L -28 -46 M 14 24 L 28 46 M -14 24 L -28 46", 7f)) }
    add("Whale", 1.15f, 0.95f) { fill("M -104 10 C -96 -56 10 -56 44 -6 C 60 14 70 6 74 -14 C 56 -20 54 -44 62 -58 C 74 -56 84 -48 88 -38 C 94 -50 104 -56 114 -56 C 118 -36 110 -20 94 -12 C 100 60 30 78 -30 74 C -80 72 -108 50 -104 10 Z", path("O -62 8 7"), lines("M -102 30 C -70 54 -30 50 -8 34", 6f)); line("M -40 -54 L -40 -72 Q -44 -88 -60 -84 M -40 -72 Q -36 -88 -20 -84", 8f) }
    add("Octopus") { fill("M -56 0 C -70 -110 70 -110 56 0 C 60 30 90 20 96 50 C 80 50 70 60 52 44 C 50 70 66 74 60 94 C 40 90 30 70 26 50 C 20 70 14 78 0 96 C -14 78 -20 70 -26 50 C -30 70 -40 90 -60 94 C -66 74 -50 70 -52 44 C -70 60 -80 50 -96 50 C -90 20 -60 30 -56 0 Z", path("O -20 -14 11 O 20 -14 11"), lines("M -12 12 Q 0 22 12 12", 6f)) }
    add("Jellyfish", 0.9f, 1.1f) { fill(both("M 0 -96 C 60 -96 82 -40 80 0 Q 66 14 54 0 Q 40 14 27 0 Q 14 14 0 0 Z")); line("M -54 14 C -70 40 -40 60 -56 96 M -20 14 C -34 44 -6 64 -20 100 M 18 14 C 32 44 4 64 18 100 M 54 14 C 70 40 40 60 56 96", 8f, 0.8f) }
    add("Crab", 1.15f, 0.9f) { fill("E 0 22 60 40", path("O -20 8 7 O 20 8 7"), lines("M -16 32 Q 0 44 16 32", 6f)); line("M -52 4 L -80 -16 M 52 4 L 80 -16 M -56 36 L -92 46 M 56 36 L 92 46 M -46 52 L -78 76 M 46 52 L 78 76", 9f); at(-84f, -40f, 1f, -20f) { fill("O 0 0 28", path("M 0 0 L -14 -40 L 18 -40 Z")) }; at(84f, -40f, 1f, 20f) { fill("O 0 0 28", path("M 0 0 L 14 -40 L -18 -40 Z")) } }
    add("Ladybug", 0.95f, 1.05f) { fill("M -34 -50 C -34 -92 34 -92 34 -50 Z"); line("M -14 -76 L -28 -100 M 14 -76 L 28 -100", 6f); fill("E 0 22 78 74", lines("M 0 -44 L 0 100", 7f), path("O -36 -8 14 O 36 -8 14 O -44 36 14 O 44 36 14 O -20 66 11 O 20 66 11")) }
    add("Bee", 1.1f, 1f) { at(-10f, -44f, 1f, -24f) { fill("E 0 0 24 42", a = 0.6f) }; at(30f, -44f, 1f, 24f) { fill("E 0 0 22 38", a = 0.6f) }; fill("M -88 24 C -80 -20 40 -28 66 0 L 98 20 L 66 42 C 40 74 -80 68 -88 24 Z", path("O -66 14 6"), path("M -40 -20 L -20 -20 L -20 70 L -40 70 Z M 0 -20 L 20 -20 L 20 70 L 0 70 Z M 40 -20 L 56 -20 L 56 70 L 40 70 Z")); line("M -76 -4 Q -84 -26 -98 -28", 6f) }
    add("Dragonfly") { fill("E 0 -70 14 14 E 0 -34 12 24 B -6 -14 6 100 6"); at(0f, -40f, 1f, -10f) { fill("E 54 0 48 13", a = 0.75f) }; at(0f, -40f, 1f, 190f) { fill("E 54 0 48 13", a = 0.75f) }; at(0f, -24f, 1f, 18f) { fill("E 48 0 42 12", a = 0.75f) }; at(0f, -24f, 1f, 162f) { fill("E 48 0 42 12", a = 0.75f) } }
    add("Starfish") { around(5) { fill("M -26 -10 C -22 -60 -14 -98 0 -98 C 14 -98 22 -60 26 -10 L 0 14 Z") }; fill("O 0 0 34"); }
    add("Scallop shell") { fill(both("M 0 -92 Q 14 -96 24 -84 Q 44 -88 54 -68 Q 76 -66 78 -44 Q 98 -32 88 -10 L 26 62 L 40 62 L 40 86 L 0 86 Z"), lines("M 0 52 L 0 -74 M 6 52 L 34 -66 M -6 52 L -34 -66 M 14 52 L 64 -42 M -14 52 L -64 -42", 6f)) }

    cat = "Plants"
    add("Rose", 0.9f, 1.15f) { fill("O 0 -46 52", lines(spiral(4f, 40f, 1.8f), 8f).apply { offset(0f, -46f * unit) }); line("M 0 6 L 0 108", 9f); fill("M 4 70 C 20 34 56 36 72 34 C 66 64 40 80 4 70 Z M -4 88 C -20 56 -50 58 -66 58 C -60 84 -36 98 -4 88 Z") }
    add("Tulip", 0.8f, 1.15f) { fill("M -46 -104 L -22 -74 L 0 -108 L 22 -74 L 46 -104 C 60 -40 40 0 0 0 C -40 0 -60 -40 -46 -104 Z"); line("M 0 0 L 0 108", 9f); fill("M 2 104 C 10 50 40 34 68 20 C 70 64 44 96 2 104 Z M -2 104 C -10 60 -36 50 -60 40 C -60 74 -40 98 -2 104 Z") }
    add("Sunflower") { around(16) { fill("M -13 -40 Q -16 -74 0 -100 Q 16 -74 13 -40 Z", a = if (it % 2 == 0) 1f else 0.7f) }; fill("O 0 0 42", lines("O 0 0 34", 5f), path("O 0 0 6 O 16 0 5 O -16 0 5 O 8 14 5 O -8 14 5 O 8 -14 5 O -8 -14 5")) }
    add("Cherry blossom") { around(5) { fill("M 0 -8 C -50 -44 -40 -92 -14 -98 L 0 -82 L 14 -98 C 40 -92 50 -44 0 -8 Z") }; around(5) { fill("O 0 -38 0.1"); }; fill("O 0 0 10") }
    add("Lotus", 1.15f, 0.8f) { for ((d, a) in listOf(-74f to 0.55f, 74f to 0.55f, -40f to 0.75f, 40f to 0.75f, 0f to 1f)) at(0f, 56f, 1f, d) { fill("M 0 0 C -40 -40 -30 -90 0 -122 C 30 -90 40 -40 0 0 Z", a = a) } }
    add("Maple leaf") { fill(both("M 0 -100 L 16 -66 L 34 -76 L 28 -34 L 52 -58 L 58 -44 L 92 -46 L 78 -12 L 96 0 L 40 38 L 46 56 L 6 48 L 6 100 L 0 100 Z")) }
    add("Fern", 0.8f, 1.15f) { line("M 0 110 Q -8 0 6 -106", 6f); for (i in 0 until 9) { val y = 84f - i * 21f; val l = 1f - i * 0.085f; at(0f, y, l, -28f) { fill("M 0 0 Q 40 -20 78 -4 Q 40 14 0 0 Z") }; at(0f, y, l, 208f) { fill("M 0 0 Q 40 -14 78 4 Q 40 20 0 0 Z") } } }
    add("Mushroom") { fill(both("M 0 -92 C 64 -92 98 -40 94 4 Q 92 14 80 14 L 0 14 Z"), path("O -44 -34 15 O 6 -58 17 O 50 -24 13 O -6 -12 10")); fill(both("M 0 22 L 26 22 C 22 50 30 70 36 88 Q 34 96 24 96 L 0 96 Z")) }
    add("Cactus", 0.9f, 1.1f) { line("M 0 90 L 0 -72", 40f); line("M 0 30 L 58 30 L 58 -22 M 0 50 L -56 50 L -56 10", 24f); fill("R -44 88 44 104") }
    add("Pine tree", 0.8f, 1.1f) { fill(both("M 0 -106 L 34 -52 L 20 -52 L 50 -4 L 32 -4 L 68 60 L 12 60 L 12 98 L 0 98 Z")) }
    add("Palm leaf") { line("M -86 92 Q -30 0 88 -92", 6f); for (i in 0 until 8) { val f = 0.15f + i * 0.11f; val x = -86f + 174f * f - 14f * (1f - f) * f * 4f; val y = 92f - 184f * f + 4f * (1f - f) * f * 4f; val l = 0.55f + 0.5f * sin(f * 3.1f); at(x, y, l, -88f) { fill("M 0 0 Q 32 -12 66 6 Q 30 12 0 0 Z") }; at(x, y, l, 0f) { fill("M 0 0 Q 32 -12 66 6 Q 30 12 0 0 Z") } } }
    add("Acorn", 0.8f, 1.05f) { fill("B -8 -100 8 -70 6"); fill(both("M 0 -78 C 50 -78 76 -44 72 -22 L 0 -22 Z"), lines("M -50 -22 L 0 -74 M -16 -22 L 30 -70 M 50 -22 L 0 -74 M 16 -22 L -30 -70", 5f)); fill(both("M 0 -12 L 62 -12 C 62 50 30 76 0 98 Z")) }

    cat = "Food"
    add("Apple", 1f, 1.1f) { fill(both("M 0 -46 C 34 -72 92 -58 88 4 C 84 60 46 104 0 84 Z")); line("M 0 -50 Q 0 -78 10 -100", 9f); fill("M 10 -62 C 16 -98 46 -100 66 -94 C 62 -66 36 -56 10 -62 Z") }
    add("Cherries") { fill("O -46 48 38 O 44 58 38", lines("M -62 40 Q -58 26 -46 24 M 28 50 Q 32 36 44 34", 7f)); line("M -42 14 Q -20 -40 24 -90 M 42 24 Q 44 -30 24 -90", 7f); fill("M 24 -90 C 50 -112 84 -96 96 -76 C 70 -58 40 -62 24 -90 Z") }
    add("Strawberry", 0.95f, 1.1f) { fill(both("M 0 -56 C 50 -72 88 -46 78 -6 C 66 44 30 84 0 100 Z"), path("E -36 -22 5 8 E 0 -26 5 8 E 36 -22 5 8 E -20 10 5 8 E 20 10 5 8 E 0 44 5 8 E -46 8 4 7 E 46 8 4 7")); fill(both("M 0 -106 L 7 -76 L 48 -90 L 34 -66 L 60 -56 L 24 -52 L 0 -38 Z")) }
    add("Citrus slice") { fill("O 0 0 98 O 0 0 86"); around(8) { fill("M 0 -12 L 26 -70 Q 0 -86 -26 -70 Z") } }
    add("Watermelon slice", 1.1f, 0.75f) { fill("M -84 -46 L 84 -46 C 80 22 40 44 0 44 C -40 44 -80 22 -84 -46 Z", path("E -40 -20 5 9 E 0 -22 5 9 E 40 -20 5 9 E -20 14 5 9 E 20 14 5 9")); fill("M -104 -46 L -94 -46 C -90 26 -44 54 0 54 C 44 54 90 26 94 -46 L 104 -46 C 102 40 50 68 0 68 C -50 68 -102 40 -104 -46 Z") }
    add("Banana", 1.1f, 0.9f) { fill("M -88 -56 L -74 -72 L -64 -62 C -50 10 20 40 84 6 L 100 14 L 96 32 C 40 84 -60 70 -84 -44 Z", lines("M -70 -46 C -50 30 20 56 88 20", 5f)) }
    add("Donut") { fill("O 0 0 98 O 0 0 32", lines("M -60 -30 L -48 -46 M -10 -64 L 10 -62 M 50 -46 L 62 -32 M 66 14 L 62 34 M 24 60 L 6 66 M -40 52 L -54 40 M -72 10 L -70 -4", 9f)) }
    add("Cupcake", 0.95f, 1.1f) { fill("O 0 -92 12"); fill(both("M 0 -84 C 30 -84 34 -62 26 -54 C 60 -54 60 -26 46 -20 C 86 -20 84 14 60 14 L 0 14 Z"), lines("M -26 -46 Q 10 -34 30 -52 M -46 -12 Q 10 6 48 -18", 6f)); fill("M -58 24 L 58 24 L 42 98 L -42 98 Z", lines("M -26 26 L -20 96 M 26 26 L 20 96 M 0 26 L 0 96", 6f, false)) }
    add("Ice cream", 0.7f, 1.2f) { fill("M -54 -22 C -70 -120 70 -120 54 -22 Q 44 -6 32 -20 Q 20 0 6 -18 Q -8 4 -22 -18 Q -40 0 -54 -22 Z", lines("M -30 -60 Q -24 -80 -8 -84", 7f)); fill("M -46 4 L 46 4 L 0 114 Z", lines("M -40 34 L 20 0 M -22 66 L 50 14 M -20 0 L 34 34 M -46 10 L 18 68", 5f)) }
    add("Pizza slice", 0.95f, 1.1f) { fill("M -78 -60 L 78 -60 L 0 104 Z", path("O -28 -34 15 O 30 -26 15 O -2 20 14 O 2 -48 0.1")); fill("B -88 -96 88 -68 14") }
    add("Cookie") { fill("O 0 0 96", path("O 82 -72 34 O 52 -92 16 O 96 -30 14"), path("O -40 -36 12 O 6 -14 12 O -46 26 13 O 10 50 13 O 54 20 11 O -6 -66 9")) }
    add("Lollipop", 0.75f, 1.2f) { fill("O 0 -48 64", lines(spiral(2f, 54f, 1.9f), 9f).apply { offset(0f, -48f * unit) }); line("M 0 18 L 0 112", 10f) }

    cat = "Weather & space"
    add("Rain cloud") { fill("M -62 14 C -112 10 -106 -50 -62 -48 C -54 -96 20 -100 34 -56 C 86 -66 108 10 62 14 Z"); line("M -46 36 L -58 66 M -8 36 L -28 88 M 30 36 L 18 66 M 62 36 L 44 84", 9f) }
    add("Storm cloud") { fill("M -62 4 C -112 0 -106 -58 -62 -56 C -54 -102 20 -106 34 -64 C 86 -74 108 0 62 4 Z"); fill("M 8 14 L -28 58 L -4 58 L -18 102 L 34 42 L 8 42 L 26 14 Z") }
    add("Sun and cloud", 1.15f, 0.95f) { at(30f, -26f) { around(10) { line("M 0 -50 L 0 -66", 9f) }; fill("O 0 0 38") }; val d = "M -62 72 C -116 70 -108 10 -62 12 C -54 -34 10 -36 24 4 C 72 -4 90 68 46 72 Z"; p.blendMode = android.graphics.BlendMode.DST_OUT; line(d, 20f); p.blendMode = null; fill(d) }
    add("Rainbow", 1.1f, 0.7f) { for (i in 0 until 4) { val r = 92f - i * 19f; line("M ${-r} 50 C ${-r} ${50 - r * 1.34f} $r ${50 - r * 1.34f} $r 50", 11f, 1f - i * 0.18f) } }
    add("Umbrella") { fill(both("M 0 -90 C 56 -90 98 -48 98 4 Q 84 -12 66 4 Q 50 -14 33 4 Q 16 -14 0 4 Z")); line("M 0 -100 L 0 74 C 0 100 -36 100 -36 74", 9f) }
    add("Tornado", 1f, 1.1f) { for (i in 0 until 7) { val f = i / 6f; at(sin(f * 5f) * 12f - f * 10f, -84f + i * 29f) { fill("E 0 0 ${88f - 76f * f} ${13f - 4f * f}", a = 1f - 0.07f * i) } } }
    add("Ringed planet", 1.25f, 0.95f) { fill("O 0 0 60", lines("M -58 -14 Q 0 6 54 -30 M -40 44 Q 10 50 52 22", 6f)); at(0f, 0f, 1f, -20f) { p.blendMode = android.graphics.BlendMode.DST_OUT; line("M -58 0 C -58 30 58 30 58 0", 24f); p.blendMode = null; line("M -58 -10 C -140 0 -120 34 0 24 C 120 34 140 0 58 -10", 11f) } }
    add("Rocket", 0.85f, 1.2f) { fill(both("M 0 -110 C 36 -76 42 -20 34 40 L 0 40 Z"), path("O 0 -34 15 O 0 -34 8")); fill("M 40 -4 L 72 44 L 66 66 L 36 46 Z M -40 -4 L -72 44 L -66 66 L -36 46 Z"); fill("M -22 50 L 22 50 Q 18 82 0 112 Q -18 82 -22 50 Z", a = 0.75f) }
    add("Flying saucer", 1.15f, 0.9f) { fill("M -46 -18 C -42 -80 42 -80 46 -18 Q 0 -4 -46 -18 Z", a = 0.8f); fill("E 0 6 104 26", path("O -62 6 7 O -22 12 7 O 22 12 7 O 62 6 7")); fade("M -34 34 L 34 34 L 66 88 L -66 88 Z", 0f, 30f, 0f, 90f, 0.7f, 0f) }
    add("Galaxy") { glow(0f, 0f, 44f, 1f, 0.3f); for (k in 0..1) for (i in 0 until 26) { val f = i / 25f; val a = k * 3.1416f + f * 4.6f; val r = 14f + f * 74f; glow(cos(a) * r, sin(a) * r, 22f - 12f * f, 0.95f - 0.5f * f, 0.2f) } }
    add("Satellite") { at(0f, 0f, 1f, -35f) { fill("B -20 -30 20 30 6"); fill("R -96 -22 -34 22", lines("M -76 -24 L -76 24 M -55 -24 L -55 24 M -98 0 L -30 0", 5f, false)); fill("R 34 -22 96 22", lines("M 76 -24 L 76 24 M 55 -24 L 55 24 M 98 0 L 30 0", 5f, false)); line("M -34 0 L 34 0 M 0 30 L 0 48", 7f); fill("M -28 72 Q 0 30 28 72 Z") } }
    add("Shooting star", 1.3f, 1f) { fade("M 60 -62 L -126 56 L 34 -8 Z", 40f, -40f, -120f, 54f, 0.9f, 0f); fade("M 76 -20 L -60 88 L 56 14 Z", 56f, 0f, -60f, 86f, 0.7f, 0f); at(62f, -34f, 0.52f, 10f) { fill("M 0 -100 L 28 -36 L 96 -31 L 44 14 L 60 81 L 0 45 L -60 81 L -44 14 L -96 -31 L -28 -36 Z") } }

    cat = "Objects"
    add("Balloon", 0.75f, 1.2f) { fill("M 0 32 C -80 -10 -70 -112 0 -112 C 70 -112 80 -10 0 32 L 12 44 L -12 44 Z", lines("M -34 -56 Q -30 -82 -8 -90", 8f)); line("M 0 44 C 20 66 -20 86 2 112", 5f) }
    add("Gift box") { fill("R -76 -10 76 90", path("R -13 -12 13 92")); fill("R -90 -46 90 -18", path("R -13 -48 13 -16")); fill("R -13 -46 13 90", a = 0.6f); line("M 0 -50 C -60 -56 -60 -104 -30 -98 C -10 -94 0 -70 0 -50 C 0 -70 10 -94 30 -98 C 60 -104 60 -56 0 -50", 11f) }
    add("Bell") { fill(both("M 0 -96 Q 12 -96 12 -82 C 54 -74 56 -30 60 14 Q 64 36 84 52 L 84 64 L 0 64 Z")); fill("M -22 74 L 22 74 C 20 102 -20 102 -22 74 Z") }
    add("Key", 1.2f, 0.6f) { fill("O -72 0 44 O -72 0 22"); fill("M -32 -9 L 112 -9 L 112 38 L 92 38 L 92 9 L 74 9 L 74 30 L 54 30 L 54 9 L -32 9 Z") }
    add("Padlock", 0.9f, 1.1f) { line("M -40 -10 L -40 -44 C -40 -112 40 -112 40 -44 L 40 -10", 18f); fill("B -72 -16 72 98 14", path("O 0 32 15"), path("M -8 36 L 8 36 L 13 70 L -13 70 Z")) }
    add("Light bulb", 0.85f, 1.15f) { fill("M -30 42 C -30 10 -70 0 -70 -44 C -70 -132 70 -132 70 -44 C 70 0 30 10 30 42 Z", lines("M -16 40 L -22 -14 L -6 -4 L 0 -18 L 6 -4 L 22 -14 L 16 40", 5f)); fill("B -28 50 28 64 6 B -28 70 28 84 6 M -16 90 L 16 90 L 0 106 Z") }
    add("Envelope", 1.1f, 0.8f) { fill("B -98 -66 98 66 10", lines("M -92 -56 L 0 16 L 92 -56 M -90 58 L -28 -4 M 90 58 L 28 -4", 8f)) }
    add("Paper plane") { fill("M -100 0 L 100 -86 L -30 24 Z"); fill("M 100 -86 L 52 84 L -14 38 Z", a = 0.75f); fill("M -30 34 L -26 88 L 4 56 Z") }
    add("Anchor") { fill("O 0 -78 20 O 0 -78 9"); line("M 0 -58 L 0 84 M -32 -34 L 32 -34", 13f); line("M -78 22 C -70 74 -30 90 0 88 C 30 90 70 74 78 22", 14f); fill("M -98 36 L -80 -6 L -54 32 Z M 98 36 L 80 -6 L 54 32 Z") }
    add("Sword", 0.6f, 1.25f) { fill("M 0 -120 L 19 -92 L 19 46 L -19 46 L -19 -92 Z", lines("M 0 -84 L 0 20", 4f)); fill("B -52 46 52 64 8 B -10 62 10 100 3 O 0 106 14") }
    add("Shield", 0.95f, 1.1f) { val d = "M 0 -100 C 30 -78 60 -76 82 -76 C 90 20 50 76 0 102 Z"; fill(both(d)); p.blendMode = android.graphics.BlendMode.DST_OUT; at(0f, 0f, 0.83f) { fill(both(d)) }; p.blendMode = null; at(0f, 0f, 0.7f) { fill(both(d), path("R -7 -120 7 120 M 0 0 Z")); }; }
    add("Potion", 0.85f, 1.15f) { fill("B -24 -106 24 -88 6"); fill("M -16 -82 L 16 -82 L 16 -34 C 50 -20 72 8 72 40 C 72 90 40 100 0 100 C -40 100 -72 90 -72 40 C -72 8 -50 -20 -16 -34 Z", path("M -56 26 Q -28 10 0 26 Q 28 42 56 26 C 60 0 40 -14 6 -26 L 6 -74 L -6 -74 L -6 -26 C -40 -14 -60 0 -56 26 Z"), path("O -22 60 9 O 18 72 7 O 26 50 5")) }
    add("Die") { at(0f, 0f, 1f, -10f) { fill("B -80 -80 80 80 20", path("O -44 -44 14 O 44 -44 14 O 0 0 14 O -44 44 14 O 44 44 14")) } }
    add("Puzzle piece") { fill("M -80 -50 L -22 -50 C -34 -100 34 -100 22 -50 L 62 -50 L 62 -8 C 112 -20 112 48 62 36 L 62 88 L 22 88 C 34 44 -34 44 -22 88 L -80 88 L -80 36 C -36 48 -36 -20 -80 -8 Z") }
    add("Horseshoe", 0.95f, 1.05f) { fill(both("M 0 -98 C 70 -98 96 -30 74 36 L 56 90 L 22 90 L 24 74 L 36 34 C 50 -10 36 -56 0 -56 Z"), path("O -56 0 7 O 56 0 7 O -46 -44 7 O 46 -44 7 O -48 44 7 O 48 44 7 O 0 -78 7")) }
    add("Camera", 1.1f, 0.9f) { fill("M -40 -56 L -26 -80 L 26 -80 L 40 -56 L 84 -56 Q 98 -56 98 -42 L 98 62 Q 98 76 84 76 L -84 76 Q -98 76 -98 62 L -98 -42 Q -98 -56 -84 -56 Z", path("O 0 10 44"), path("O 74 -34 9")); fill("O 0 10 34 O 0 10 18") }

    cat = "Faces & signs"
    add("Smiley") { fill("O 0 0 98", path("E -34 -26 11 17 E 34 -26 11 17"), lines("M -52 22 Q 0 82 52 22", 11f)) }
    add("Wink") { fill("O 0 0 98", path("E -34 -26 11 17"), lines("M 20 -22 Q 34 -36 50 -22", 10f), path("M -50 18 L 52 18 Q 40 72 0 72 Q -40 72 -50 18 Z")) }
    add("Surprised face") { fill("O 0 0 98", path("O -34 -24 14 O 34 -24 14 E 0 42 18 24"), lines("M -48 -60 Q -34 -72 -22 -62 M 48 -60 Q 34 -72 22 -62", 7f)) }
    add("Skull", 0.95f, 1.1f) { fill(both("M 0 -98 C 70 -98 100 -34 80 14 Q 74 34 50 38 L 46 82 Q 46 94 36 94 L 0 94 Z"), path("E -36 -8 22 24 E 36 -8 22 24 M 0 22 L 13 46 L -13 46 Z"), lines("M -16 66 L -16 96 M 16 66 L 16 96 M 0 66 L 0 96", 6f)) }
    add("Lips", 1.15f, 0.7f) { fill("M -108 -4 C -70 -30 -40 -62 -18 -56 Q 0 -50 0 -42 Q 0 -50 18 -56 C 40 -62 70 -30 108 -4 C 60 70 -60 70 -108 -4 Z", path("M -84 -4 Q -40 -20 0 -10 Q 40 -20 84 -4 Q 40 10 0 6 Q -40 10 -84 -4 Z")) }
    add("Speech bubble", 1.1f, 1f) { fill("M -78 -82 L 78 -82 Q 100 -82 100 -60 L 100 22 Q 100 44 78 44 L -10 44 L -54 90 L -48 44 L -78 44 Q -100 44 -100 22 L -100 -60 Q -100 -82 -78 -82 Z", path("O -44 -18 13 O 0 -18 13 O 44 -18 13")) }
    add("Thought bubble") { for ((x, y, r) in listOf(Triple(-48f, -26f, 42f), Triple(-10f, -54f, 42f), Triple(42f, -40f, 44f), Triple(58f, -8f, 36f), Triple(10f, 0f, 44f), Triple(-40f, 2f, 38f))) fill("O $x $y $r"); fill("O -52 60 18 O -78 88 11") }
    add("Exclamation mark", 0.5f, 1.1f) { fill("M -26 -92 Q 0 -112 26 -92 L 14 34 Q 0 44 -14 34 Z O 0 78 22") }
    add("Question mark", 0.8f, 1.1f) { line("M -48 -50 C -46 -106 56 -106 52 -46 C 48 -10 0 -6 0 34", 26f); fill("O 0 82 18") }
    add("Peace sign") { line("O 0 0 86 M 0 -86 L 0 86 M 0 0 L -61 61 M 0 0 L 61 61", 17f) }
    add("Yin yang") { fill("M 0 -96 C 127 -96 127 96 0 96 C 64 96 64 0 0 0 C -64 0 -64 -96 0 -96 Z", path("O 0 48 0.1"), path("O 2 -46 14")); line("O 0 0 92", 8f); fill("O 0 48 14") }
    add("Power symbol") { line("M -46 -62 C -110 -10 -78 86 0 86 C 78 86 110 -10 46 -62 M 0 -92 L 0 -6", 21f) }
    add("Signal waves", 1.1f, 0.95f) { fill("O 0 66 17"); line("M -36 24 Q 0 -8 36 24", 16f); line("M -64 -8 Q 0 -62 64 -8", 16f, 0.85f); line("M -92 -40 Q 0 -114 92 -40", 16f, 0.7f) }
    val heart = "M 0 90 C -128 0 -72 -98 0 -36 C 72 -98 128 0 0 90 Z"
    add("Broken heart") { fill(heart, lines("M 4 -66 L -16 -24 L 14 0 L -12 32 L 6 56 L 0 104", 13f, false)) }
    add("Winged heart", 1.5f, 0.9f) { at(0f, 6f, 0.66f) { fill(heart) }; for (s in listOf(1f, -1f)) { c.save(); c.scale(s, 1f); fill("M 56 -6 C 74 -66 120 -76 146 -66 C 146 -50 140 -42 134 -38 C 140 -24 126 -14 118 -14 C 120 2 100 10 92 8 C 86 22 66 24 54 18 Z"); c.restore() } }
    add("Arrowed heart", 1.25f, 1f) { fill(heart, lines("M -80 44 L 80 -44", 24f, false)); line("M -116 64 L 104 -57", 10f, 1f, false); fill("M 122 -67 L 84 -66 L 100 -36 Z"); line("M -116 64 L -118 42 M -116 64 L -98 78 M -100 55 L -102 33 M -100 55 L -82 69", 8f) }

    cat = "Magic & energy"
    fun tri(turn: Float, r: Float) = "M ${pol(turn, r)} L ${pol(turn + 120f, r)} ${pol(turn + 240f, r)} Z"
    add("Magic circle") { line("O 0 0 95 O 0 0 80", 5f); line(tri(-90f, 80f) + " " + tri(90f, 80f), 5f); line("O 0 0 24", 5f); around(12) { line("M 0 -84 L 0 -91", 6f) }; fill("O 0 0 9") }
    add("Hexagram") { line(tri(-90f, 92f) + " " + tri(90f, 92f), 14f, 1f, false) }
    add("Pentacle") { line("O 0 0 92", 10f); line("M ${pol(-90f, 88f)} L ${pol(54f, 88f)} ${pol(198f, 88f)} ${pol(-18f, 88f)} ${pol(126f, 88f)} Z", 9f) }
    add("Moon and star") { fill("M 20 -96 C -60 -100 -110 -40 -98 22 C -84 96 10 116 66 58 C -30 76 -72 -36 20 -96 Z"); at(44f, -14f, 0.42f) { fill("M 0 -100 L 28 -36 L 96 -31 L 44 14 L 60 81 L 0 45 L -60 81 L -44 14 L -96 -31 L -28 -36 Z") } }
    add("Magic wand") { line("M -80 88 L 14 -14", 15f); at(36f, -38f, 0.5f, 12f) { fill("M 0 -100 L 28 -36 L 96 -31 L 44 14 L 60 81 L 0 45 L -60 81 L -44 14 L -96 -31 L -28 -36 Z") }; for ((x, y, s) in listOf(Triple(-34f, -66f, 0.24f), Triple(80f, 24f, 0.22f), Triple(-6f, -94f, 0.14f))) at(x, y, s) { fill("M 0 -100 Q 8 -8 100 0 Q 8 8 0 100 Q -8 8 -100 0 Q -8 -8 0 -100 Z") } }
    add("Vortex") { around(6) { fill("M 8 -6 C 60 -30 92 10 78 58 C 66 20 40 4 4 10 Z") } }
    add("Shockwave") { glow(0f, 0f, 60f, 0.5f); line("O 0 0 92", 6f, 0.9f); line("O 0 0 82", 14f, 0.45f); line("O 0 0 68", 14f, 0.2f) }
    add("Sword slash", 1.25f, 0.8f) { fade("M -118 54 C -70 -70 70 -80 118 -20 C 60 -44 -40 -20 -118 54 Z", -118f, 0f, 90f, 0f, 0.15f, 1f); line("M -84 66 C -40 14 30 -4 84 10", 4f, 0.6f) }
    add("Impact") { around(12, 6f) { val l = if (it % 2 == 0) 100 else 66; fill("M -9 -34 L 0 -$l L 9 -34 Z") }; fill("O 0 0 16") }
    add("Ice crystal", 0.8f, 1.2f) { fill("M 0 -114 L 34 -50 L 26 66 L 0 104 L -26 66 L -34 -50 Z", lines("M 0 -112 L 0 102 M -34 -50 L 0 -34 L 34 -50", 5f)); fill("M 44 6 L 66 34 L 56 88 L 34 96 Z M -44 -14 L -70 24 L -58 84 L -34 94 Z", a = 0.75f) }
    add("Fireball", 1.5f, 0.95f) { fade("M 62 -62 C 10 -80 -60 -60 -140 -76 C -96 -50 -80 -40 -104 -20 C -90 -16 -84 -4 -146 14 C -100 14 -90 28 -110 52 C -60 44 0 84 62 62 Z", 40f, 0f, -140f, 0f, 0.9f, 0.1f); glow(62f, 0f, 72f, 1f, 0.72f) }
    add("Portal", 0.85f, 1.15f) { p.style = android.graphics.Paint.Style.FILL; fill("E 0 0 74 106 E 0 0 58 88"); for (i in 0 until 3) line(curve { f -> val a = f * 4.4f + i * 2.09f; val r = 0.2f + 0.72f * f; cos(a) * 58f * r to sin(a) * 88f * r }, 9f, 0.75f) }
    add("Angel wings", 1.5f, 0.95f) { for (s in listOf(1f, -1f)) { c.save(); c.scale(s, 1f); fill("M 10 40 C 0 -40 50 -90 142 -84 C 146 -62 134 -48 122 -42 C 130 -26 116 -10 104 -8 C 108 8 92 22 80 22 C 82 38 66 48 54 46 C 50 64 24 70 10 40 Z", lines("M 34 -20 Q 80 -56 122 -44 M 32 4 Q 70 -18 104 -10 M 30 26 Q 56 10 80 20", 5f)); c.restore() } }
    add("Atom") { around(3) { if (it < 3) { c.rotate(-60f * it); line("E 0 0 96 34", 7f) } }; fill("O 0 0 15") }
    add("DNA", 0.7f, 1.2f) { for (i in 0 until 9) { val y = -100f + i * 25f; val x = 44f * sin(y / 100f * 4.7f); line("M ${-x} $y L $x $y", 6f, 0.6f) }; for (s in listOf(1f, -1f)) line(curve { f -> val y = -108f + 216f * f; s * 44f * sin(y / 100f * 4.7f) to y }, 11f) }
    add("Smoke ring") { for (i in 0 until 16) { val a = i / 16f * 6.2831855f; glow(cos(a) * 66f, sin(a) * 62f, 30f + 8f * sin(i * 2.3f), 0.55f, 0.1f) } }

    check(out.size == 100) { "${out.size} shapes" }
    return out
}
