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

/* 50 Background Effects (part 3 of 4: City, Neon, Stage, Space, Planet, Magic, Game, Tech, Tile, Carpet). */

internal fun GenReg.bgMore7Fx() {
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

    fun city(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl city skyline backdrop.", c1, c2, c3) { x, y ->
        val ny = y / max(1f, h.toFloat())
        val bx = floor(x / max(10f, min(w, h) * 0.08f)).toInt()
        val bh = 0.42f + 0.35f * hash(bx, 2)
        if (ny > bh) col("c1") else mix(col("c2"), col("c3"), cl(ny * 1.4f))
    }
    city(EffectType.BG2_CITY_CYBER, "Cyber city 2", 0xFF0D0820, 0xFF24104A, 0xFFFF2E93)
    city(EffectType.BG2_CITY_NOIR, "Noir city", 0xFF08080C, 0xFF212529, 0xFF6C757D)
    city(EffectType.BG2_CITY_SUNSET, "Sunset city 2", 0xFF1A0B2E, 0xFF9D0208, 0xFFFF9F1C)
    city(EffectType.BG2_CITY_PIXEL, "Pixel city", 0xFF0F1028, 0xFF232659, 0xFFFFD166)
    city(EffectType.BG2_CITY_PASTEL, "Pastel city", 0xFF2B2D42, 0xFFFFAFCC, 0xFFA2D2FF)

    fun neon(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = linesBg(t0, lbl, "$lbl glowing neon backdrop.", c1, c2, c3, LINES) { x, y, lp ->
        val sc = max(12f, (0.06f + p("size") * 0.12f) * min(w, h))
        val u = (x + y) / sc - sp * t; val v = (x - y) / sc + sp * t
        val l1 = lp.cover(u, v, 0.08f, 0.01f)
        val l2 = lp.cover(v, u, 0.08f, 0.01f)
        mix(col("c1"), mix(col("c2"), col("c3"), l2), max(l1, l2))
    }
    neon(EffectType.BG2_NEON_ARCADE, "Arcade neon", 0xFF090814, 0xFF00F5D4, 0xFFFF2E93)
    neon(EffectType.BG2_NEON_CLUB, "Club neon", 0xFF0B0418, 0xFF9B5DE5, 0xFFF15BB5)
    neon(EffectType.BG2_NEON_SIGN, "Neon sign glow", 0xFF0A0A10, 0xFFFFBE0B, 0xFFFB5607)
    neon(EffectType.BG2_NEON_TUNNEL, "Neon tunnel 2", 0xFF050510, 0xFF3A86FF, 0xFF00F5D4)
    neon(EffectType.BG2_NEON_RAIN, "Neon rain", 0xFF060A14, 0xFF00E5FF, 0xFFFF006E)

    fun stage(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl stage lighting backdrop.", c1, c2, c3) { x, y ->
        val d = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / max(1f, min(w, h) * 0.45f)
        mix(col("c3"), mix(col("c2"), col("c1"), cl(d)), cl(d * 1.1f))
    }
    stage(EffectType.BG2_STAGE_VELVET, "Velvet stage", 0xFF2B0308, 0xFF7A0918, 0xFFFFD166)
    stage(EffectType.BG2_STAGE_SPOT, "Stage spot", 0xFF0B0C14, 0xFF282B3E, 0xFFFFE699)
    stage(EffectType.BG2_STAGE_DISCO, "Disco stage", 0xFF140826, 0xFFFF2E93, 0xFF00F5D4)
    stage(EffectType.BG2_STAGE_LASER, "Laser stage", 0xFF040814, 0xFF00FF66, 0xFF00E5FF)
    stage(EffectType.BG2_STAGE_CONCERT, "Concert stage", 0xFF10041C, 0xFF7209B7, 0xFFFF9E00)

    fun space(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl deep-space backdrop.", c1, c2, c3) { x, y ->
        val r = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / max(1f, min(w, h) * 0.45f)
        val a = atan2(y - cy, x - cx) / TAU
        val arm = 0.5f + 0.5f * cos(TAU * (a * 2f + r * 1.6f - sp * t * 0.5f))
        mix(col("c1"), mix(col("c2"), col("c3"), arm), arm * exp(-r * 1.5f))
    }
    space(EffectType.BG2_SPACE_VOID, "Deep void", 0xFF020206, 0xFF141428, 0xFF4361EE)
    space(EffectType.BG2_SPACE_QUASAR, "Quasar", 0xFF060414, 0xFF7B2CBF, 0xFFFFD6FF)
    space(EffectType.BG2_SPACE_PULSAR, "Pulsar 2", 0xFF03071E, 0xFF3A86FF, 0xFF80FFDB)
    space(EffectType.BG2_SPACE_COMET, "Comet trail", 0xFF080B1A, 0xFF00B4D8, 0xFFFFEA70)
    space(EffectType.BG2_SPACE_ECLIPSE, "Solar eclipse", 0xFF020206, 0xFFFF6D00, 0xFFFFEA00)

    fun planet(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl planetary backdrop.", c1, c2, c3) { x, y ->
        val d = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / max(1f, min(w, h) * 0.32f)
        val band = 0.5f + 0.5f * sin(TAU * (y / max(1f, h * 0.12f) + sp * t * 0.25f))
        if (d < 1f) mix(col("c2"), col("c3"), band) else col("c1")
    }
    planet(EffectType.BG2_PLANET_RING, "Ringed world", 0xFF080914, 0xFF7209B7, 0xFF4CC9F0)
    planet(EffectType.BG2_PLANET_GAS, "Gas giant 2", 0xFF090418, 0xFFE07A5F, 0xFFF4A261)
    planet(EffectType.BG2_PLANET_MOON, "Lunar orb", 0xFF04060E, 0xFF8D99AE, 0xFFEDF2F4)
    planet(EffectType.BG2_PLANET_ALIEN, "Alien world", 0xFF0A140E, 0xFF2D6A4F, 0xFF95D5B2)
    planet(EffectType.BG2_PLANET_SUN, "Blazing sun", 0xFF1A0500, 0xFFFF4D00, 0xFFFFEA00)

    fun magic(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl magical aura backdrop.", c1, c2, c3) { x, y ->
        val sc = max(12f, min(w, h) * 0.08f)
        val (f1, _) = vor(x / sc + cos(TAU * sp * t) * 0.2f, y / sc + sin(TAU * sp * t) * 0.2f, 1f)
        mix(col("c1"), mix(col("c2"), col("c3"), cl(1f - f1 * 2f)), sm(0.35f, 0.05f, f1))
    }
    magic(EffectType.BG2_MAGIC_RUNE, "Runic glow", 0xFF120624, 0xFF7B2CBF, 0xFFFFD166)
    magic(EffectType.BG2_MAGIC_FAIRY, "Fairy glow", 0xFF2B193D, 0xFF9D4EDD, 0xFFFFC8DD)
    magic(EffectType.BG2_MAGIC_CRYSTAL, "Crystal aura", 0xFF0A1428, 0xFF00B4D8, 0xFFCAF0F8)
    magic(EffectType.BG2_MAGIC_POTION, "Potion swirl", 0xFF102418, 0xFF52B788, 0xFFD8F3DC)
    magic(EffectType.BG2_MAGIC_AURA, "Arcane mist", 0xFF1A0836, 0xFFF72585, 0xFF4CC9F0)

    fun game(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl retro game backdrop.", c1, c2, c3) { x, y ->
        val sc = max(8f, min(w, h) * 0.06f)
        val ix = floor(x / sc).toInt(); val iy = floor(y / sc).toInt()
        val h0 = hash(ix, iy, 4)
        if (h0 > 0.72f) (if (h0 > 0.86f) col("c3") else col("c2")) else col("c1")
    }
    game(EffectType.BG2_GAME_PIXEL, "Pixel world", 0xFF0F1028, 0xFF232659, 0xFFFFD166)
    game(EffectType.BG2_GAME_RPG, "RPG dungeon", 0xFF1B1B24, 0xFF3A3A50, 0xFFE63946)
    game(EffectType.BG2_GAME_SCI, "Sci-fi deck", 0xFF0B132B, 0xFF1C2541, 0xFF00F5D4)
    game(EffectType.BG2_GAME_RETRO, "8-bit sky", 0xFF1D3557, 0xFF457B9D, 0xFFF1FAEE)
    game(EffectType.BG2_GAME_HUD, "Tactical HUD", 0xFF04140A, 0xFF1B4332, 0xFF52B788)

    fun tech(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = linesBg(t0, lbl, "$lbl digital tech backdrop.", c1, c2, c3, LINES) { x, y, lp ->
        val sc = max(12f, (0.06f + p("size") * 0.1f) * min(w, h))
        val trace = max(lp.cover(x / sc, y / sc, 0.08f, 0.02f), lp.cover(y / sc, x / sc, 0.08f, 0.02f))
        mix(col("c1"), mix(col("c2"), col("c3"), 0.5f + 0.5f * sin(TAU * sp * t)), trace)
    }
    tech(EffectType.BG2_TECH_CIRCUIT, "Circuitry 2", 0xFF071E12, 0xFF1B4332, 0xFF52B788)
    tech(EffectType.BG2_TECH_BINARY, "Binary stream", 0xFF020B04, 0xFF00FF41, 0xFFADFF2F)
    tech(EffectType.BG2_TECH_HOLO, "Holo deck", 0xFF021018, 0xFF00B4D8, 0xFF90E0EF)
    tech(EffectType.BG2_TECH_SCAN, "Scanner grid", 0xFF0B132B, 0xFF3A86FF, 0xFF80FFDB)
    tech(EffectType.BG2_TECH_RADAR, "Radar sweep", 0xFF04140A, 0xFF00FF66, 0xFF2B9348)

    fun tile(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = linesBg(t0, lbl, "$lbl tiled architectural backdrop.", c1, c2, c3, LINES, patterns = false) { x, y, lp ->
        val bh = max(8f, (0.04f + p("size") * 0.08f) * min(w, h)); val bw = bh * 2f
        val row = floor(y / bh).toInt()
        val fx = fr(x / bw + if (row % 2 == 0) 0f else 0.5f); val fy = fr(y / bh)
        if (fx < 0.06f * lp.w || fy < 0.1f * lp.w) col("c3") else mix(col("c1"), col("c2"), hash(floor(x / bw).toInt(), row))
    }
    tile(EffectType.BG2_TILE_SUBWAY, "Subway tile 2", 0xFFF1F3F5, 0xFFDEE2E6, 0xFFADB5BD)
    tile(EffectType.BG2_TILE_MOSAIC, "Mosaic tile", 0xFF1D3557, 0xFF457B9D, 0xFFF1FAEE)
    tile(EffectType.BG2_TILE_HEX, "Hex tile", 0xFF2B2D42, 0xFF8D99AE, 0xFFEDF2F4)
    tile(EffectType.BG2_TILE_BRICK, "Brick tile 2", 0xFF9B2226, 0xFFAE2012, 0xFFE9D8A6)
    tile(EffectType.BG2_TILE_TERRAZZO, "Terrazzo 2", 0xFFF4F1DE, 0xFFE07A5F, 0xFF3D405B)

    fun carpet(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl patterned carpet backdrop.", c1, c2, c3) { x, y ->
        val sc = max(12f, (0.06f + p("size") * 0.1f) * min(w, h))
        val ix = floor(x / sc).toInt(); val iy = floor(y / sc).toInt()
        val h0 = hash(ix, iy, 7)
        if (h0 > 0.72f) (if (h0 > 0.86f) col("c2") else col("c3")) else col("c1")
    }
    carpet(EffectType.BG2_CARPET_90S, "90s carpet 2", 0xFF0A0814, 0xFFFF006E, 0xFF3A86FF)
    carpet(EffectType.BG2_CARPET_HOTEL, "Hotel carpet", 0xFF370617, 0xFFD00000, 0xFFFFBA08)
    carpet(EffectType.BG2_CARPET_BOWLING, "Bowling alley", 0xFF10002B, 0xFF00F5D4, 0xFFFF2E93)
    carpet(EffectType.BG2_CARPET_CASINO, "Casino carpet", 0xFF081C15, 0xFF2D6A4F, 0xFFFFD166)
    carpet(EffectType.BG2_CARPET_CINEMA, "Cinema carpet", 0xFF141422, 0xFFE63946, 0xFFFFD166)
}
