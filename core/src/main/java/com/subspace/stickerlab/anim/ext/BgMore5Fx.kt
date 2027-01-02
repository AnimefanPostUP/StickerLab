package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ModBlend
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/* 50 Background Effects (part 1 of 4: Plasma, Voronoi, Grid, Stripes, Dots, Waves, Rings, Spirals, Checkers, Stars). */

internal fun GenReg.bgMore5Fx() {
    val B = EffectGroup.BACKGROUND
    /** The names of the colors of the ones made of lines ([linesBg]). */
    val LINES = listOf("Color 1", "Color 2", "Accent")
    fun bg(t0: EffectType, lbl: String, about: String, c1: Long, c2: Long, c3: Long, fn: Gx.(Float, Float) -> Int) = fx(
        t0, lbl, B, about,
        listOf(amount("Strength", 1f), size(), speed("Speed / loop", -4, 4, 1)),
        field(160) { if (amt <= 0f) null else FieldFn { x, y -> fade(fn(x, y), amt) } },
        colors = listOf(col("c1", "Color 1", c1), col("c2", "Color 2", c2), col("c3", "Accent", c3)),
        blend = ModBlend.OVER, clip = false,
    )

    fun plasma(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl animated plasma backdrop.", c1, c2, c3) { x, y ->
        val nx = x / max(1f, w.toFloat()) * (3f + p("size") * 5f); val ny = y / max(1f, h.toFloat()) * (3f + p("size") * 5f)
        val v = (sin(nx + TAU * sp * t) + sin(ny - TAU * sp * t) + sin((nx + ny) * 0.7f + TAU * sp * t)) / 3f * 0.5f + 0.5f
        if (v < 0.5f) mix(col("c1"), col("c2"), v * 2f) else mix(col("c2"), col("c3"), (v - 0.5f) * 2f)
    }
    plasma(EffectType.BG2_PLASMA_NEON, "Neon plasma", 0xFF1A0033, 0xFFFF2E93, 0xFF00F5D4)
    plasma(EffectType.BG2_PLASMA_PASTEL, "Pastel plasma", 0xFFFFC8DD, 0xFFBDE0FE, 0xFFCDB4DB)
    plasma(EffectType.BG2_PLASMA_FIRE, "Fire plasma", 0xFF2B0500, 0xFFFF4D00, 0xFFFFEA00)
    plasma(EffectType.BG2_PLASMA_OCEAN, "Ocean plasma", 0xFF03045E, 0xFF0077B6, 0xFF90E0EF)
    plasma(EffectType.BG2_PLASMA_TOXIC, "Toxic plasma", 0xFF081C15, 0xFF52B788, 0xFFD8F3DC)

    fun vorBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = linesBg(t0, lbl, "$lbl cellular Voronoi backdrop.", c1, c2, c3, LINES, patterns = false) { x, y, lp ->
        val sc = max(12f, (0.06f + p("size") * 0.14f) * min(w, h))
        val (f1, f2) = vor(x / sc + cos(TAU * sp * t) * 0.25f, y / sc + sin(TAU * sp * t) * 0.25f, 1f)
        mix(mix(col("c1"), col("c2"), cl(f1)), col("c3"), lp.edge(0.1f, 0.01f, f2 - f1))
    }
    vorBg(EffectType.BG2_VORONOI_GOLD, "Gold Voronoi", 0xFF2B1E00, 0xFFB07D2B, 0xFFFFEA70)
    vorBg(EffectType.BG2_VORONOI_ICE, "Ice Voronoi", 0xFF0A2463, 0xFF3E92CC, 0xFFE6F8FF)
    vorBg(EffectType.BG2_VORONOI_LAVA, "Lava Voronoi", 0xFF1A0905, 0xFF9E1B1B, 0xFFFF7B00)
    vorBg(EffectType.BG2_VORONOI_CANDY, "Candy Voronoi", 0xFFFFAFCC, 0xFFA2D2FF, 0xFFFFFFFF)
    vorBg(EffectType.BG2_VORONOI_CYBER, "Cyber Voronoi", 0xFF0B0914, 0xFF7209B7, 0xFF00F5D4)

    fun gridBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = linesBg(t0, lbl, "$lbl scrolling grid backdrop.", c1, c2, c3, LINES) { x, y, lp ->
        val sc = max(10f, (0.05f + p("size") * 0.12f) * min(w, h))
        val u = x / sc - sp * t; val v = y / sc - sp * t
        val gx = lp.cover(u, v, 0.07f, 0.01f)
        val gy = lp.cover(v, u, 0.07f, 0.01f)
        mix(col("c1"), mix(col("c2"), col("c3"), gy), max(gx, gy))
    }
    gridBg(EffectType.BG2_GRID_SYNTH, "Synth grid", 0xFF0D0221, 0xFFFF2E93, 0xFF00F5D4)
    gridBg(EffectType.BG2_GRID_MATRIX, "Matrix grid", 0xFF020B04, 0xFF00FF41, 0xFFADFF2F)
    gridBg(EffectType.BG2_GRID_BLUEPRINT, "Blueprint grid 2", 0xFF0B3C78, 0xFF4DABF7, 0xFFFFFFFF)
    gridBg(EffectType.BG2_GRID_RETRO, "Retro grid", 0xFF14141C, 0xFFFFBE0B, 0xFFFF006E)
    gridBg(EffectType.BG2_GRID_LASER, "Laser grid", 0xFF05050A, 0xFFFF0055, 0xFF00E5FF)

    fun stripeBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = linesBg(t0, lbl, "$lbl scrolling stripe backdrop.", c1, c2, c3, LINES) { x, y, lp ->
        val sc = max(10f, (0.05f + p("size") * 0.14f) * min(w, h))
        val k = lp.stripes(fr((x + y) / sc - sp * t), (x - y) / sc, 0.33f, 0.66f)
        mix(col("c1"), if (k >= 0f) col("c2") else col("c3"), abs(k))
    }
    stripeBg(EffectType.BG2_STRIPE_CANDY, "Candy stripes", 0xFFFFFFFF, 0xFFFF4D6D, 0xFFFFB3C1)
    stripeBg(EffectType.BG2_STRIPE_BEE, "Bumblebee stripes", 0xFF14141C, 0xFFFFD166, 0xFFF4A261)
    stripeBg(EffectType.BG2_STRIPE_ZEBRA, "Zebra stripes", 0xFF101014, 0xFFFFFFFF, 0xFFE5E5E5)
    stripeBg(EffectType.BG2_STRIPE_SUNSET, "Sunset stripes", 0xFF590D22, 0xFFFF4D6D, 0xFFFFD166)
    stripeBg(EffectType.BG2_STRIPE_NEON, "Neon stripes", 0xFF0B0914, 0xFF00F5D4, 0xFF9B5DE5)

    fun dotsBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl animated dot-grid backdrop.", c1, c2, c3) { x, y ->
        val sc = max(8f, (0.04f + p("size") * 0.1f) * min(w, h))
        val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc - sp * t * 0.5f) - 0.5f
        val r = 0.25f + 0.12f * sin(TAU * sp * t)
        mix(col("c1"), col("c2"), sm(r + 0.05f, r - 0.05f, sqrt(fx * fx + fy * fy)))
    }
    dotsBg(EffectType.BG2_DOTS_COMIC, "Comic dots", 0xFFFFBE0B, 0xFFFF006E, 0xFF3A86FF)
    dotsBg(EffectType.BG2_DOTS_LED, "LED dots", 0xFF0A0C10, 0xFF00FF9F, 0xFF00B8FF)
    dotsBg(EffectType.BG2_DOTS_PASTEL, "Pastel dots", 0xFFFFF0F5, 0xFFFF8FAB, 0xFFA2D2FF)
    dotsBg(EffectType.BG2_DOTS_DISCO, "Disco dots", 0xFF141422, 0xFFFF2E93, 0xFFFFD166)
    dotsBg(EffectType.BG2_DOTS_BOBA, "Boba dots", 0xFFF3E5D8, 0xFF2B1B17, 0xFFDDB892)

    fun waveBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl flowing wave backdrop.", c1, c2, c3) { x, y ->
        val ny = y / max(1f, h.toFloat())
        val wv = 0.5f + 0.22f * sin(TAU * (x / max(1f, w.toFloat()) * (1f + p("size") * 3f) - sp * t))
        if (ny > wv) mix(col("c2"), col("c3"), cl((ny - wv) * 2f)) else col("c1")
    }
    waveBg(EffectType.BG2_WAVE_OCEAN, "Ocean waves 2", 0xFF90E0EF, 0xFF0077B6, 0xFF03045E)
    waveBg(EffectType.BG2_WAVE_SILK, "Silk waves", 0xFF2B193D, 0xFF9D4EDD, 0xFFFFC8DD)
    waveBg(EffectType.BG2_WAVE_AUDIO, "Audio waves", 0xFF080914, 0xFF00F5D4, 0xFF3A86FF)
    waveBg(EffectType.BG2_WAVE_AURORA, "Aurora waves", 0xFF050814, 0xFF00F59B, 0xFF8338EC)
    waveBg(EffectType.BG2_WAVE_HEAT, "Heat waves", 0xFF2B0900, 0xFFFF6D00, 0xFFFFEA00)

    fun ringBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = linesBg(t0, lbl, "$lbl concentric ring backdrop.", c1, c2, c3, LINES) { x, y, lp ->
        val r = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / max(1f, min(w, h) * 0.5f)
        val n = 3f + p("size") * 5f
        val u = r * n - sp * t; val q = fr(u)
        mix(col("c1"), mix(col("c2"), col("c3"), q), lp.cover(u, turnsOf(y - cy, x - cx) * 16f, 0.3f, 0f, TAU * r * n / 16f))
    }
    ringBg(EffectType.BG2_RING_SONAR, "Sonar rings 2", 0xFF04140A, 0xFF00FF66, 0xFFADFF2F)
    ringBg(EffectType.BG2_RING_TARGET, "Target rings", 0xFFFFFFFF, 0xFFE63946, 0xFF1D3557)
    ringBg(EffectType.BG2_RING_PORTAL, "Portal rings", 0xFF0A0218, 0xFF9D4EDD, 0xFF00F5D4)
    ringBg(EffectType.BG2_RING_RIPPLE, "Water ripples", 0xFF03045E, 0xFF00B4D8, 0xFFCAF0F8)
    ringBg(EffectType.BG2_RING_ORBIT, "Orbit rings 2", 0xFF080914, 0xFF4361EE, 0xFF4CC9F0)

    fun spiralBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = linesBg(t0, lbl, "$lbl spinning spiral backdrop.", c1, c2, c3, LINES) { x, y, lp ->
        val dx = x - cx; val dy = y - cy
        val r = sqrt(dx * dx + dy * dy) / max(1f, min(w, h) * 0.2f)
        val a = atan2(dy, dx) / TAU
        val q = fr(a * 4f + r * (1f + p("size") * 2f) - sp * t)
        mix(col("c1"), mix(col("c2"), col("c3"), sm(0.5f, 1f, q)), abs(lp.stripes(q, r, 0.5f, 1f)))
    }
    spiralBg(EffectType.BG2_SPIRAL_CANDY, "Candy spiral", 0xFFFFFFFF, 0xFFFF4D6D, 0xFFFFB3C1)
    spiralBg(EffectType.BG2_SPIRAL_GALAXY, "Galaxy spiral", 0xFF060414, 0xFF7B2CBF, 0xFFFFD6FF)
    spiralBg(EffectType.BG2_SPIRAL_VORTEX, "Vortex spiral", 0xFF0A0218, 0xFF00F5D4, 0xFF9D4EDD)
    spiralBg(EffectType.BG2_SPIRAL_HYPNO, "Hypno spiral", 0xFF000000, 0xFFFFFFFF, 0xFFFF006E)
    spiralBg(EffectType.BG2_SPIRAL_SHELL, "Seashell spiral", 0xFFFFF3E0, 0xFFFFAB91, 0xFF8D6E63)

    fun checkerBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl scrolling checkerboard backdrop.", c1, c2, c3) { x, y ->
        val sc = max(10f, (0.05f + p("size") * 0.14f) * min(w, h))
        val on = (floor(x / sc - sp * t).toInt() + floor(y / sc - sp * t).toInt()) and 1
        if (on == 0) col("c1") else col("c2")
    }
    checkerBg(EffectType.BG2_CHECKER_CHESS, "Chessboard", 0xFF14141C, 0xFFF8F9FA, 0xFFADB5BD)
    checkerBg(EffectType.BG2_CHECKER_PICNIC, "Picnic gingham", 0xFFFFFFFF, 0xFFE63946, 0xFFFFB3C1)
    checkerBg(EffectType.BG2_CHECKER_RACING, "Racing flag", 0xFF0B090A, 0xFFFFFFFF, 0xFFE5383B)
    checkerBg(EffectType.BG2_CHECKER_VAPOR, "Vaporwave grid", 0xFFFF70A6, 0xFF70D6FF, 0xFFFF9770)
    checkerBg(EffectType.BG2_CHECKER_PIXEL, "Pixel checker", 0xFF2B2D42, 0xFF8D99AE, 0xFFEDF2F4)

    fun starBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl twinkling starfield backdrop.", c1, c2, c3) { x, y ->
        val st = hash(x.toInt(), y.toInt(), 3)
        val tw = if (st > 0.98f) 0.5f + 0.5f * sin(TAU * (sp * t + st * 10f)) else 0f
        mix(mix(col("c1"), col("c2"), cl(y / max(1f, h.toFloat()))), col("c3"), tw)
    }
    starBg(EffectType.BG2_STAR_NIGHT, "Starry night", 0xFF080B1A, 0xFF141B38, 0xFFFFFFFF)
    starBg(EffectType.BG2_STAR_WARP, "Star warp", 0xFF04060E, 0xFF1B263B, 0xFF4CC9F0)
    starBg(EffectType.BG2_STAR_SPARKLE, "Sparkle night", 0xFF240046, 0xFF5A189A, 0xFFFFD166)
    starBg(EffectType.BG2_STAR_GOLD, "Gold starlight", 0xFF1A1408, 0xFF3D2E0A, 0xFFFFEA70)
    starBg(EffectType.BG2_STAR_NEBULA, "Star nebula", 0xFF090418, 0xFF7209B7, 0xFF80FFDB)
}
