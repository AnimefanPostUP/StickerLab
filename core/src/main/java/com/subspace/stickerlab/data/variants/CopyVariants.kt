package com.subspace.stickerlab.data.variants

import com.subspace.stickerlab.data.EffectType.*
import com.subspace.stickerlab.data.FxFamily
import com.subspace.stickerlab.data.FxVariant
import com.subspace.stickerlab.data.family

/** The options of Copy formation by number, as anim/ext/CopyFormationFx.kt lists them. */
private const val grid = 0; private const val honey = 1; private const val ring = 2; private const val twoRings = 3; private const val rings = 4; private const val spiral = 5
private const val sunflower = 6; private const val heart = 7; private const val star = 8; private const val triangle = 9; private const val diamond = 10; private const val square = 11
private const val flower = 12; private const val infinity = 13; private const val vee = 14; private const val cross = 15; private const val arch = 16; private const val wave = 17
private const val zigzag = 18; private const val row = 19; private const val column = 20; private const val diagonal = 21; private const val scattered = 22; private const val pyramid = 23

private const val still = 0; private const val hop = 1; private const val sway = 2; private const val spin = 3; private const val pulse = 4; private const val blink = 5
private const val turnOver = 6; private const val squash = 7; private const val circle = 8; private const val along = 9; private const val wheel = 10; private const val breathe = 11
private const val pop = 12; private const val dance = 13; private const val shiver = 14; private const val apart = 15

/** Without the element itself: the copies fill its place. */
private val alone = "hideOwn" to 1

private fun c(name: String, shape: Int, move: Int, count: Int, size: Float, vararg p: Pair<String, Number>, colors: Map<String, Long> = emptyMap()) =
    com.subspace.stickerlab.data.v(name, COPY_FORMATION, "shape" to shape, "move" to move, "count" to count, "size" to size, *p, colors = colors)

/** The 60 variants of Copy formation: its shapes, movements, orders and colors put together. */
internal val copyVariants: List<FxFamily> = listOf(
    family(
        COPY_FORMATION,
        // grids
        c("Hopping grid", grid, hop, 25, 0.22f, alone, "order" to 3),
        c("Card wall", grid, turnOver, 16, 0.3f, alone, "order" to 2),
        c("Pop-art wall", grid, still, 16, 0.38f, alone, "look" to 4, "spread" to 1),
        c("Blinking lights", grid, blink, 36, 0.18f, alone, "order" to 5, "power" to 1, "speed" to 3),
        c("Checker flip", grid, squash, 25, 0.26f, alone, "mirror" to 1, "order" to 6, "look" to 5, "power" to 0.8f),
        c("Conveyor belts", grid, along, 24, 0.2f, alone, "spread" to 1),
        c("Honeycomb pulse", honey, pulse, 36, 0.2f, alone, "order" to 2, "spread" to 1),
        c("Rainbow comb", honey, sway, 25, 0.24f, alone, "look" to 1, "run" to 1),
        // rings
        c("Rainbow wheel", ring, wheel, 14, 0.2f, "look" to 1, "face" to 1),
        c("Round dance", ring, dance, 9, 0.28f, "flat" to 0.75f, "layer" to 2, "order" to 6, "spread" to 1),
        c("Wreath", ring, still, 24, 0.24f, "face" to 1, "mirror" to 1),
        c("Halo of ghosts", ring, breathe, 16, 0.3f, "fade" to 0.5f, "look" to 2, "order" to 0, "spread" to 0.6f),
        c("Saucer ride", ring, along, 12, 0.18f, "flat" to 1, "spread" to 1.1f, "layer" to 2),
        c("Clockwork", twoRings, wheel, 24, 0.17f, "sizes" to 2, "face" to 2),
        c("Double halo", twoRings, blink, 21, 0.2f, "look" to 3, "power" to 0.8f, "order" to 6),
        c("Target", rings, still, 37, 0.17f, alone, "look" to 6, "spread" to 1),
        c("Shockwave crowd", rings, hop, 37, 0.18f, alone, "order" to 2, "power" to 1, "flat" to 0.6f, "spread" to 1.2f),
        c("Firework", rings, apart, 37, 0.16f, alone, "look" to 4, "order" to 0, "power" to 0.7f, "spread" to 0.55f),
        // spirals
        c("Snail shell", spiral, still, 26, 0.32f, alone, "sizes" to 2, "face" to 3),
        c("Down the drain", spiral, along, 28, 0.22f, "speed" to -1, "face" to 3, "sizes" to 2, "spread" to 1.1f),
        c("Hypno spiral", spiral, wheel, 40, 0.16f, "look" to 3, "spread" to 1.1f, "speed" to 2),
        c("Sunflower", sunflower, still, 55, 0.18f, alone, "sizes" to 1, "face" to 1),
        c("Fountain", sunflower, along, 45, 0.14f, "spread" to 1.3f, "sizes" to 2),
        c("Glitter disc", sunflower, turnOver, 50, 0.13f, alone, "order" to 5, "speed" to 3, "look" to 2),
        // hearts and stars
        c("Beating heart", heart, breathe, 20, 0.16f, "order" to 0, "speed" to 2, "power" to 0.35f, "look" to 2, colors = mapOf("c1" to 0xFFFF2E63, "c2" to 0xFFFF9AB8)),
        c("Heart parade", heart, along, 18, 0.18f, "mirror" to 1),
        c("Love letters", heart, pop, 22, 0.2f, "edge" to 0.12f),
        c("Walk of fame", star, along, 20, 0.16f, "look" to 1),
        c("Twinkling star", star, pulse, 20, 0.16f, "speed" to 2, "look" to 3, "order" to 6, colors = mapOf("c1" to 0xFFFFD23F, "c2" to 0xFFFFF6C8)),
        c("Spinning star", star, wheel, 20, 0.17f, "face" to 1),
        c("Flower crown", flower, sway, 25, 0.18f, "face" to 1, "look" to 1),
        c("Blooming", flower, breathe, 30, 0.14f, "look" to 2, "order" to 2, "power" to 0.7f),
        // corners
        c("Bermuda triangle", triangle, along, 15, 0.2f, "fade" to 0.3f, "look" to 5),
        c("Warning triangle", triangle, blink, 18, 0.16f, "order" to 0, "power" to 0.9f, "look" to 3, "speed" to 2, colors = mapOf("c1" to 0xFFFFC400, "c2" to 0xFF1A1A1A)),
        c("Diamond ring", diamond, spin, 16, 0.18f),
        c("Baseball run", diamond, along, 4, 0.28f, "face" to 0),
        c("Photo frame", square, still, 24, 0.24f, "spread" to 1.05f, "around" to 1, "mirror" to 1),
        c("Marquee lights", square, blink, 28, 0.16f, "spread" to 1.05f, "around" to 1, "speed" to 4, "power" to 0.9f, "order" to 6),
        c("Border patrol", square, along, 20, 0.16f, "spread" to 1.05f, "around" to 1, "face" to 3),
        // lines
        c("Race track", infinity, along, 16, 0.2f, "face" to 3, "spread" to 1),
        c("Rainbow loop", infinity, still, 26, 0.18f, "look" to 1, "run" to 1, "spread" to 1),
        c("Bird migration", vee, squash, 11, 0.2f, "sizes" to 1, "angle" to 90, "spread" to 0.9f, "speed" to 4),
        c("Bowling pins", pyramid, shiver, 10, 0.24f, alone, "angle" to 180, "power" to 0.8f),
        c("Card house", pyramid, squash, 15, 0.26f, alone, "order" to 4, "power" to 0.4f),
        c("Human pyramid", pyramid, sway, 21, 0.24f, alone, "power" to 0.2f, "mirror" to 3, "order" to 4),
        c("X marks", cross, pulse, 20, 0.18f, alone, "order" to 2, "look" to 3),
        c("Four ways out", cross, apart, 16, 0.2f, "power" to 1, "face" to 1, "spread" to 0.6f),
        c("Rainbow bridge", arch, hop, 13, 0.2f, "look" to 1, "face" to 1, "spread" to 1),
        c("Juggling", arch, along, 5, 0.22f, "face" to 4, "spread" to 0.9f),
        c("Sea of copies", wave, along, 18, 0.2f, "spread" to 1.2f, "order" to 1),
        c("Jump rope", wave, circle, 15, 0.2f, "power" to 1, "spread" to 1.1f, "speed" to 2),
        c("Lightning line", zigzag, blink, 24, 0.18f, "look" to 2, "power" to 1, "speed" to 3, "spread" to 1.1f, colors = mapOf("c1" to 0xFFFFF27A, "c2" to 0xFF7AD7FF)),
        c("Ticker tape", row, along, 9, 0.22f, alone, "spread" to 1.3f, "around" to 1),
        c("Mexican wave", row, hop, 12, 0.2f, alone, "power" to 1, "spread" to 1.1f),
        c("Shrinking row", row, still, 9, 0.4f, "sizes" to 5, "look" to 6, "spread" to 1),
        c("Elevator", column, along, 6, 0.24f, alone, "spread" to 1.2f, "speed" to -1),
        c("Domino slant", diagonal, sway, 14, 0.24f, alone, "power" to 1, "spread" to 1.1f, "look" to 7),
        // all over
        c("Popcorn", scattered, pop, 40, 0.22f, alone, "order" to 5, "sizes" to 3, "speed" to 3, "face" to 4, "around" to 1, "spread" to 1),
        c("Sticker album", scattered, still, 30, 0.26f, alone, "edge" to 0.15f, "sizes" to 3, "face" to 4, "around" to 1, "spread" to 1),
        c("Shadow crowd", scattered, sway, 34, 0.34f, "look" to 3, "flat" to 0.5f, "around" to 1, "spread" to 1.1f, "sizes" to 3, "power" to 0.3f, colors = mapOf("c1" to 0xFF1B1B2F, "c2" to 0xFF33335A)),
    ),
)
