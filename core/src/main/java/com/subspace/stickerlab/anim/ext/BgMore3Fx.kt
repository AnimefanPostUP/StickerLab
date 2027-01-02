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

/*
 * 25 Space, Sci-Fi, City & Fantasy Background Effects (ext/BgMore3Fx.kt).
 */

internal fun GenReg.bgMore3Fx() {
    val B = EffectGroup.BACKGROUND
    /** The names of the colors of the ones made of lines ([linesBg]). */
    val LINES = listOf("Base", "Mid", "Glow")

    fun bgField(
        type: EffectType, label: String, about: String,
        c1: Long, c2: Long, c3: Long = 0xFFFFFFFF,
        fn: Gx.(Float, Float) -> Int,
    ) = fx(
        type, label, B, about,
        listOf(amount("Strength", 1f), size(), speed("Speed / loop", -4, 4, 1)),
        field(160) { if (amt <= 0f) null else FieldFn { x, y -> fade(fn(x, y), amt) } },
        colors = listOf(col("c1", "Base", c1), col("c2", "Mid", c2), col("c3", "Glow", c3)),
        blend = ModBlend.OVER, clip = false,
    )

    bgField(EffectType.BG_DEEP_NEBULA, "Cosmic nebula", "Swirling magenta and cyan cosmic dust clouds.", 0xFF090418, 0xFF7209B7, 0xFF4CC9F0) { x, y ->
        val sc = max(18f, (0.1f + p("size") * 0.16f) * min(w, h))
        val n0 = fbm(x / sc + cos(TAU * sp * t) * 0.35f, y / sc + sin(TAU * sp * t) * 0.35f, 3)
        if (n0 < 0.5f) mix(col("c1"), col("c2"), n0 * 2f) else mix(col("c2"), col("c3"), (n0 - 0.5f) * 2f)
    }

    bgField(EffectType.BG_CYBER_TUNNEL, "Cyber wireframe tunnel", "A glowing neon tunnel zooming forward.", 0xFF050510, 0xFF00F5D4, 0xFFFF2E93) { x, y ->
        val dx = (x - cx) / max(1f, min(w, h) * 0.5f); val dy = (y - cy) / max(1f, min(w, h) * 0.5f)
        val r = max(0.05f, sqrt(dx * dx + dy * dy))
        val z = fr(1f / r - sp * t * 1.5f)
        val a = fr(atan2(dy, dx) / TAU * 8f)
        val grid = max(sm(0.08f, 0.01f, abs(z - 0.5f)), sm(0.08f, 0.01f, abs(a - 0.5f)))
        mix(col("c1"), mix(col("c2"), col("c3"), r), grid * cl(r * 1.8f))
    }

    bgField(EffectType.BG_HYPERDRIVE_STARS, "Hyperdrive streaks", "Stars stretching into bright warp streaks.", 0xFF04060E, 0xFF4EA8DE, 0xFFFFFFFF) { x, y ->
        val dx = x - cx; val dy = y - cy
        val r = sqrt(dx * dx + dy * dy) / max(1f, min(w, h) * 0.5f)
        val a = floor((atan2(dy, dx) / TAU + 1f) * 48f)
        val st = fr(r * 2f - sp * t + hash(a.toInt(), 1))
        val streak = exp(-((st - 0.85f) / 0.1f).let { it * it }) * cl(r * 1.5f)
        mix(col("c1"), mix(col("c2"), col("c3"), streak), streak)
    }

    bgField(EffectType.BG_SYNTHWAVE_HORIZON, "Synthwave sun", "Striped retro synthwave sun setting behind a dark horizon.", 0xFF1A0836, 0xFFFF2E93, 0xFFFFD166) { x, y ->
        val ny = y / max(1f, h.toFloat())
        val d = sqrt((x - cx) * (x - cx) + (y - h * 0.45f) * (y - h * 0.45f)) / max(1f, min(w, h) * 0.28f)
        val sun = sm(1.02f, 0.96f, d) * (if (ny > 0.35f && fr(ny * 18f - sp * t) < 0.35f) 0f else 1f)
        if (ny > 0.58f) col("c1") else mix(mix(col("c1"), col("c2"), ny * 1.4f), col("c3"), sun * cl(1f - ny))
    }

    bgField(EffectType.BG_BLACK_HOLE_BG, "Event horizon", "A dark gravitational singularity with a glowing accretion ring.", 0xFF020206, 0xFFFF7B00, 0xFFFFEA00) { x, y ->
        val r = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / max(1f, min(w, h) * 0.24f)
        val ring = exp(-((r - 1.1f) / 0.18f).let { it * it }) * (0.7f + 0.3f * sin(TAU * (atan2(y - cy, x - cx) / TAU * 2f - sp * t)))
        if (r < 0.85f) col("c1") else mix(col("c1"), mix(col("c2"), col("c3"), ring), cl(ring * 1.4f))
    }

    bgField(EffectType.BG_GALAXY_SWIRL, "Spiral galaxy", "Glowing spiral arms of stars rotating in deep space.", 0xFF060414, 0xFF7B2CBF, 0xFFFFD6FF) { x, y ->
        val dx = x - cx; val dy = y - cy
        val r = sqrt(dx * dx + dy * dy) / max(1f, min(w, h) * 0.45f)
        val a = atan2(dy, dx) / TAU
        val arm = 0.5f + 0.5f * cos(TAU * (a * 2f + r * 1.8f - sp * t * 0.5f))
        mix(col("c1"), mix(col("c2"), col("c3"), arm), arm * exp(-r * 1.6f))
    }

    linesBg(EffectType.BG_CONSTELLATION_MAP, "Star chart", "Deep blue celestial chart with glowing grid lines.", 0xFF0B132B, 0xFF1C2541, 0xFF6FFFE9, LINES) { x, y, lp ->
        val sc = max(18f, (0.08f + p("size") * 0.14f) * min(w, h))
        val gx = lp.cover(x / sc, y / sc, 0.04f, 0.01f)
        val gy = lp.cover(y / sc, x / sc, 0.04f, 0.01f)
        mix(col("c1"), col("c3"), max(gx, gy) * 0.4f)
    }

    linesBg(EffectType.BG_ORBITAL_RINGS, "Orbital rings", "Concentric planetary rings glowing softly.", 0xFF080914, 0xFF4361EE, 0xFF4CC9F0, LINES) { x, y, lp ->
        val r = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / max(1f, min(w, h) * 0.5f)
        val n = 4f + p("size") * 4f
        mix(col("c1"), mix(col("c2"), col("c3"), r), lp.cover(r * n - sp * t, turnsOf(y - cy, x - cx) * 16f, 0.08f, 0.01f, TAU * r * n / 16f))
    }

    bgField(EffectType.BG_ALIEN_MOONS, "Twin alien moons", "Two glowing alien moons over a violet horizon.", 0xFF190A2E, 0xFF7209B7, 0xFF80FFDB) { x, y ->
        val d1 = sqrt((x - w * 0.35f) * (x - w * 0.35f) + (y - h * 0.35f) * (y - h * 0.35f)) / max(1f, min(w, h) * 0.16f)
        val d2 = sqrt((x - w * 0.7f) * (x - w * 0.7f) + (y - h * 0.28f) * (y - h * 0.28f)) / max(1f, min(w, h) * 0.09f)
        val m1 = sm(1.05f, 0.95f, d1); val m2 = sm(1.05f, 0.95f, d2)
        mix(mix(col("c1"), col("c2"), cl(y / max(1f, h.toFloat()))), col("c3"), max(m1, m2))
    }

    bgField(EffectType.BG_SOLAR_FLARES, "Solar corona", "Radiant golden solar flares pulsing from the center.", 0xFF2B0900, 0xFFFF6D00, 0xFFFFEA00) { x, y ->
        val r = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / max(1f, min(w, h) * 0.45f)
        val a = atan2(y - cy, x - cx) / TAU
        val fl = 0.5f + 0.5f * sin(TAU * (a * 7f + sp * t))
        mix(col("c1"), mix(col("c2"), col("c3"), exp(-r * 2f)), cl((1f - r + fl * 0.25f) * 1.1f))
    }

    linesBg(EffectType.BG_HOLOGRAM_GRID, "Hologram scan", "Cyan holographic projection lines sweeping vertically.", 0xFF021018, 0xFF00B4D8, 0xFF90E0EF, LINES, patterns = false) { _, y, lp ->
        val ny = y / max(1f, h.toFloat())
        val bar = exp(-((fr(ny - sp * t) - 0.5f) / 0.1f).let { it * it })
        val ln = if (((y / lp.w).toInt() % 4) == 0) 0.45f else 1f
        mix(col("c1"), mix(col("c2"), col("c3"), bar), ln * (0.25f + 0.75f * bar))
    }

    bgField(EffectType.BG_QUANTUM_PARTICLES, "Quantum field", "Interfering quantum wave patterns shimmering in blue.", 0xFF03071E, 0xFF3A86FF, 0xFF8338EC) { x, y ->
        val sc = max(10f, min(w, h) * 0.08f)
        val v = sin(x / sc + TAU * sp * t) * cos(y / sc - TAU * sp * t) * 0.5f + 0.5f
        mix(col("c1"), mix(col("c2"), col("c3"), v), v)
    }

    bgField(EffectType.BG_PORTAL_VORTEX, "Portal vortex", "A swirling purple-and-cyan dimensional portal.", 0xFF0A0218, 0xFF9D4EDD, 0xFF00F5D4) { x, y ->
        val dx = x - cx; val dy = y - cy
        val r = sqrt(dx * dx + dy * dy) / max(1f, min(w, h) * 0.45f)
        val a = atan2(dy, dx) / TAU
        val q = fr(a * 3f + r * 2.5f - sp * t)
        mix(col("c1"), mix(col("c2"), col("c3"), q), sm(0.15f, 0.5f, q) * exp(-r * 0.8f))
    }

    bgField(EffectType.BG_NEON_METROPOLIS, "Neon skyline", "Glowing cyberpunk city blocks silhouette at night.", 0xFF0D0820, 0xFF24104A, 0xFFFF2E93) { x, y ->
        val ny = y / max(1f, h.toFloat())
        val bx = floor(x / max(12f, min(w, h) * 0.08f)).toInt()
        val bh = 0.42f + 0.35f * hash(bx, 2)
        if (ny > bh) col("c1") else mix(col("c2"), col("c3"), cl(ny * 1.4f))
    }

    bgField(EffectType.BG_RAINY_ALLEY, "Rainy neon alley", "Wet street reflections of neon pink and blue.", 0xFF0A0C16, 0xFFFF2E93, 0xFF00F5D4) { x, y ->
        val ny = cl(y / max(1f, h.toFloat()))
        val rip = 0.5f + 0.5f * sin(TAU * (y / 10f - sp * t * 2f))
        val colMix = if (x < cx) col("c2") else col("c3")
        mix(col("c1"), colMix, ny * rip * 0.7f)
    }

    bgField(EffectType.BG_ROOFTOP_TWILIGHT, "Rooftop dusk", "Warm evening city glow fading into twilight.", 0xFF1D1E4E, 0xFF8338EC, 0xFFFF9F1C) { _, y ->
        val ny = cl(y / max(1f, h.toFloat()))
        if (ny < 0.5f) mix(col("c1"), col("c2"), ny * 2f) else mix(col("c2"), col("c3"), (ny - 0.5f) * 2f)
    }

    bgField(EffectType.BG_PIXEL_CITY_NIGHT, "Pixel night sky", "Chunky retro pixel-art night sky with lit windows.", 0xFF0F1028, 0xFF232659, 0xFFFFD166) { x, y ->
        val sc = max(8f, min(w, h) * 0.06f)
        val ix = floor(x / sc).toInt(); val iy = floor(y / sc).toInt()
        val ny = y / max(1f, h.toFloat())
        if (ny > 0.55f && hash(ix, iy, 3) > 0.65f) col("c3") else mix(col("c1"), col("c2"), cl(ny))
    }

    linesBg(EffectType.BG_SUBWAY_TILES, "Subway ceramic tiles", "Clean glossy white subway tiles with subtle grout lines.", 0xFFF1F3F5, 0xFFDEE2E6, 0xFFADB5BD, LINES, patterns = false) { x, y, lp ->
        val th = max(10f, (0.04f + p("size") * 0.08f) * min(w, h)); val tw = th * 2f
        val row = floor(y / th).toInt()
        val fx = fr(x / tw + if (row % 2 == 0) 0f else 0.5f); val fy = fr(y / th)
        if (fx < 0.05f * lp.w || fy < 0.1f * lp.w) col("c3") else mix(col("c1"), col("c2"), 0.5f * fy)
    }

    bgField(EffectType.BG_ARCADE_CARPET, "90s arcade carpet", "Classic neon-on-black retro arcade carpet pattern.", 0xFF0A0814, 0xFFFF006E, 0xFF3A86FF) { x, y ->
        val sc = max(12f, (0.06f + p("size") * 0.1f) * min(w, h))
        val ix = floor(x / sc).toInt(); val iy = floor(y / sc).toInt()
        val h0 = hash(ix, iy, 5)
        val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc) - 0.5f
        val d = sqrt(fx * fx + fy * fy)
        if (h0 > 0.7f && d < 0.3f) (if (h0 > 0.85f) col("c2") else col("c3")) else col("c1")
    }

    bgField(EffectType.BG_DISCO_FLOOR_BG, "Disco dance floor", "Colorful lit square tiles flashing in rhythm.", 0xFF14141E, 0xFFFF2E93, 0xFF00F5D4) { x, y ->
        val sc = max(12f, (0.06f + p("size") * 0.12f) * min(w, h))
        val ix = floor(x / sc).toInt(); val iy = floor(y / sc).toInt()
        val fx = fr(x / sc); val fy = fr(y / sc)
        if (fx < 0.08f || fy < 0.08f) col("c1") else {
            val h0 = hash(ix, iy, 1)
            fromHsv(fr(h0 + sp * t * 0.5f), 0.8f, 0.95f, 255)
        }
    }

    bgField(EffectType.BG_STAGE_CURTAINS_BG, "Theater curtains", "Rich pleated red velvet theater curtains.", 0xFF3A040C, 0xFF8C0D1D, 0xFFD92638) { x, _ ->
        val f = 0.5f + 0.5f * sin(TAU * (x / max(1f, w * 0.12f) + 0.05f * sin(TAU * sp * t)))
        mix(col("c1"), mix(col("c2"), col("c3"), f), f)
    }

    bgField(EffectType.BG_SPOTLIGHT_STAGE_BG, "Stage spotlight", "Warm central spotlight beam on a dark stage.", 0xFF0B0C14, 0xFF282B3E, 0xFFFFE699) { x, y ->
        val d = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / max(1f, min(w, h) * 0.45f)
        mix(col("c3"), col("c1"), cl(d * 1.15f))
    }

    bgField(EffectType.BG_MAGIC_RUNES_BG, "Arcane glow", "Mystical violet-and-gold rotating magic rings.", 0xFF120624, 0xFF7B2CBF, 0xFFFFD166) { x, y ->
        val r = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / max(1f, min(w, h) * 0.45f)
        val a = atan2(y - cy, x - cx) / TAU + sp * t * 0.25f
        val ring = sm(0.05f, 0.01f, abs(r - 0.7f)) + sm(0.04f, 0.01f, abs(r - 0.45f))
        val tick = if (abs(r - 0.58f) < 0.08f && fr(a * 12f) < 0.3f) 1f else 0f
        mix(col("c1"), mix(col("c2"), col("c3"), cl(ring + tick)), cl(ring + tick * 0.8f))
    }

    bgField(EffectType.BG_FAIRY_DUST_BG, "Fairy dust", "Soft pastel bokeh sparkles floating gently.", 0xFF2B193D, 0xFF9D4EDD, 0xFFFFC8DD) { x, y ->
        val sc = max(12f, min(w, h) * 0.08f)
        val (f1, _) = vor(x / sc + cos(TAU * sp * t) * 0.2f, y / sc + sin(TAU * sp * t) * 0.2f, 1f)
        mix(col("c1"), mix(col("c2"), col("c3"), cl(1f - f1 * 2f)), sm(0.35f, 0.05f, f1))
    }

    bgField(EffectType.BG_CANDY_CLOUDS, "Cotton candy sky", "Fluffy pastel pink and sky-blue cotton candy clouds.", 0xFFA2D2FF, 0xFFFFAFCC, 0xFFFFFFFF) { x, y ->
        val sc = max(18f, (0.08f + p("size") * 0.16f) * min(w, h))
        val n0 = fbm(x / sc - sp * t, y / sc, 2)
        if (n0 < 0.5f) mix(col("c1"), col("c2"), n0 * 2f) else mix(col("c2"), col("c3"), (n0 - 0.5f) * 2f)
    }
}
