package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ModBlend
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/* 50 Background Effects (part 4 of 4: Hearts, Party, Food, Paper, Fabric, Stone, Wood, Art). */

internal fun GenReg.bgMore8Fx() {
    val B = EffectGroup.BACKGROUND
    fun bg(t0: EffectType, lbl: String, about: String, c1: Long, c2: Long, c3: Long, fn: Gx.(Float, Float) -> Int) = fx(
        t0, lbl, B, about,
        listOf(amount("Strength", 1f), size(), speed("Speed / loop", -4, 4, 1)),
        field(160) { if (amt <= 0f) null else FieldFn { x, y -> fade(fn(x, y), amt) } },
        colors = listOf(col("c1", "Base", c1), col("c2", "Pattern", c2), col("c3", "Accent", c3)),
        blend = ModBlend.OVER, clip = false,
    )

    fun heartBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl floating heart backdrop.", c1, c2, c3) { x, y ->
        val sc = max(14f, (0.07f + p("size") * 0.12f) * min(w, h))
        val fx = fr(x / sc) - 0.5f; val fy = -(fr(y / sc - sp * t) - 0.5f)
        val ax = abs(fx); val d = sqrt(ax * ax + (fy - 0.15f * ax) * (fy - 0.15f * ax))
        mix(col("c1"), col("c2"), sm(0.32f, 0.25f, d))
    }
    heartBg(EffectType.BG2_HEART_PINK, "Pink hearts", 0xFFFFE5EC, 0xFFFF8FAB, 0xFFFB6F92)
    heartBg(EffectType.BG2_HEART_RED, "Crimson hearts", 0xFF2B050A, 0xFFE63946, 0xFFFFB3C1)
    heartBg(EffectType.BG2_HEART_NEON, "Neon hearts", 0xFF0A0814, 0xFFFF2E93, 0xFF00F5D4)
    heartBg(EffectType.BG2_HEART_GOLD, "Gold hearts", 0xFF1A1408, 0xFFF5C855, 0xFFFFF4B8)
    heartBg(EffectType.BG2_HEART_PIXEL, "Pixel hearts", 0xFF141422, 0xFFFF4D6D, 0xFFFFFFFF)

    fun partyBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl festive party backdrop.", c1, c2, c3) { x, y ->
        val sc = max(10f, (0.05f + p("size") * 0.08f) * min(w, h))
        val ix = floor(x / sc).toInt(); val iy = floor(y / sc - sp * t * 2f).toInt()
        val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc - sp * t * 2f) - 0.5f
        val h0 = hash(ix, iy, 2)
        if (h0 > 0.68f && max(abs(fx), abs(fy)) < 0.26f) fromHsv(h0, 0.85f, 1f, 255) else col("c1")
    }
    partyBg(EffectType.BG2_PARTY_CONFETTI, "Confetti 2", 0xFF1A1B2E, 0xFFFF4D6D, 0xFF4CC9F0)
    partyBg(EffectType.BG2_PARTY_STREAMER, "Streamers 2", 0xFF240046, 0xFFFFBE0B, 0xFFFF006E)
    partyBg(EffectType.BG2_PARTY_BALLOON, "Balloons 2", 0xFFBDE0FE, 0xFFFFAFCC, 0xFFFFD166)
    partyBg(EffectType.BG2_PARTY_FIREWORK, "Fireworks 2", 0xFF060818, 0xFFFF4D6D, 0xFFFFD166)
    partyBg(EffectType.BG2_PARTY_GLITTER, "Glitter party", 0xFF140826, 0xFFFFD166, 0xFFFFFFFF)

    fun foodBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl cute food-themed backdrop.", c1, c2, c3) { x, y ->
        val sc = max(14f, (0.07f + p("size") * 0.12f) * min(w, h))
        val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc - sp * t * 0.5f) - 0.5f
        mix(col("c1"), col("c2"), sm(0.3f, 0.24f, sqrt(fx * fx + fy * fy)))
    }
    foodBg(EffectType.BG2_FOOD_DONUT, "Donut glaze", 0xFFFFD6E0, 0xFFFF4D6D, 0xFF4CC9F0)
    foodBg(EffectType.BG2_FOOD_PIZZA, "Pizza party", 0xFFFFD166, 0xFFD62828, 0xFFF77F00)
    foodBg(EffectType.BG2_FOOD_BOBA, "Boba tea", 0xFFF3E5D8, 0xFF2B1B17, 0xFFDDB892)
    foodBg(EffectType.BG2_FOOD_CANDY, "Candy pop", 0xFFFFC8DD, 0xFFA2D2FF, 0xFFFFAFCC)
    foodBg(EffectType.BG2_FOOD_CREAM, "Ice cream", 0xFFFFF0F5, 0xFFFF8FAB, 0xFFFFC2D1)
    foodBg(EffectType.BG2_FOOD_MELON, "Watermelon 2", 0xFFFF4D6D, 0xFF2D6A4F, 0xFF14141C)
    foodBg(EffectType.BG2_FOOD_CHOCO, "Chocolate", 0xFF3E2723, 0xFF6D4C41, 0xFFD7CCC8)
    foodBg(EffectType.BG2_FOOD_MINT, "Mint choco", 0xFFB5EAD7, 0xFF3E2723, 0xFFFFFFFF)
    foodBg(EffectType.BG2_FOOD_BERRY, "Berry mix", 0xFF590D22, 0xFFFF4D6D, 0xFF8338EC)
    foodBg(EffectType.BG2_FOOD_LEMON, "Lemonade", 0xFFFFF3B0, 0xFFFFD166, 0xFF52B788)

    fun paperBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl paper texture backdrop.", c1, c2, c3) { x, y ->
        val sc = max(14f, (0.07f + p("size") * 0.12f) * min(w, h))
        val (f1, f2) = vor(x / sc, y / sc, 1f)
        mix(col("c1"), col("c2"), cl((f2 - f1) * 1.4f))
    }
    paperBg(EffectType.BG2_PAPER_CRUMPLE, "Crumpled 2", 0xFFF8F9FA, 0xFFDEE2E6, 0xFFADB5BD)
    paperBg(EffectType.BG2_PAPER_NOTE, "Notebook 2", 0xFFFFFDF7, 0xFF90CAF9, 0xFFEF5350)
    paperBg(EffectType.BG2_PAPER_GRAPH, "Graph 2", 0xFFFCFDFD, 0xFFA5D8FF, 0xFF4DABF7)
    paperBg(EffectType.BG2_PAPER_KRAFT, "Kraft paper", 0xFFD4A373, 0xFFBC8A5F, 0xFF8B5E34)
    paperBg(EffectType.BG2_PAPER_ORIGAMI, "Origami fold", 0xFFEDF2F4, 0xFF8D99AE, 0xFF2B2D42)

    fun fabricBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl woven fabric backdrop.", c1, c2, c3) { x, y ->
        val sc = max(6f, (0.03f + p("size") * 0.06f) * min(w, h))
        val q = fr(y / sc + abs(fr(x / sc) - 0.5f))
        mix(col("c1"), col("c2"), q)
    }
    fabricBg(EffectType.BG2_FABRIC_DENIM, "Denim 2", 0xFF1D3557, 0xFF2B4C7E, 0xFF8D99AE)
    fabricBg(EffectType.BG2_FABRIC_KNIT, "Knit 2", 0xFF9E2A2B, 0xFFE09F3E, 0xFFFFF3B0)
    fabricBg(EffectType.BG2_FABRIC_PLAID, "Tartan plaid", 0xFF800F2F, 0xFF2D6A4F, 0xFFFFD166)
    fabricBg(EffectType.BG2_FABRIC_VELVET, "Plush velvet", 0xFF3C096C, 0xFF7B2CBF, 0xFFE0AAFF)
    fabricBg(EffectType.BG2_FABRIC_SILK, "Satin silk", 0xFF141852, 0xFF5941A9, 0xFFFF8C61)

    fun stoneBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl mineral stone backdrop.", c1, c2, c3) { x, y ->
        val sc = max(14f, (0.07f + p("size") * 0.14f) * min(w, h))
        val n0 = fbm(x / sc, y / sc, 4)
        val vein = sm(0.15f, 0.02f, abs(sin(TAU * (x / (sc * 2f) + n0 * 2f))))
        mix(col("c1"), col("c3"), vein * 0.65f)
    }
    stoneBg(EffectType.BG2_STONE_MARBLE, "Marble 2", 0xFFF8F9FA, 0xFFCED4DA, 0xFF495057)
    stoneBg(EffectType.BG2_STONE_GRANITE, "Granite", 0xFFADB5BD, 0xFF6C757D, 0xFF212529)
    stoneBg(EffectType.BG2_STONE_SLATE, "Dark slate", 0xFF212529, 0xFF343A40, 0xFF495057)
    stoneBg(EffectType.BG2_STONE_GOLD, "Gold leaf 2", 0xFFB07D2B, 0xFFF5C855, 0xFFFFF8D6)
    stoneBg(EffectType.BG2_STONE_SILVER, "Brushed silver", 0xFF8D99AE, 0xFFEDF2F4, 0xFF2B2D42)

    fun woodBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl natural wood grain backdrop.", c1, c2, c3) { x, y ->
        val n0 = fbm(x / max(12f, min(w, h) * 0.1f), y / max(40f, min(w, h) * 0.4f), 3)
        val q = 0.5f + 0.5f * sin(TAU * (x / 18f + n0 * 2.5f))
        mix(col("c1"), col("c2"), q)
    }
    woodBg(EffectType.BG2_WOOD_OAK, "Oak wood", 0xFF8D5524, 0xFFC68642, 0xFF4A2511)
    woodBg(EffectType.BG2_WOOD_WALNUT, "Dark walnut", 0xFF3E2723, 0xFF5D4037, 0xFF1B0F0D)
    woodBg(EffectType.BG2_WOOD_BAMBOO, "Bamboo wood", 0xFFE9C46A, 0xFFF4A261, 0xFF8D5524)
    woodBg(EffectType.BG2_WOOD_PINE, "Light pine", 0xFFF3D5B5, 0xFFD4A373, 0xFF8D5524)
    woodBg(EffectType.BG2_WOOD_CHARRED, "Charred wood", 0xFF141418, 0xFF2B2D42, 0xFF495057)

    fun artBg(t0: EffectType, lbl: String, c1: Long, c2: Long, c3: Long) = bg(t0, lbl, "$lbl artistic style backdrop.", c1, c2, c3) { x, y ->
        val sc = max(12f, (0.06f + p("size") * 0.12f) * min(w, h))
        val n0 = fbm(x / sc + cos(TAU * sp * t) * 0.2f, y / sc + sin(TAU * sp * t) * 0.2f, 5)
        if (n0 < 0.5f) mix(col("c1"), col("c2"), n0 * 2f) else mix(col("c2"), col("c3"), (n0 - 0.5f) * 2f)
    }
    artBg(EffectType.BG2_ART_COMIC, "Comic pop", 0xFFFFBE0B, 0xFFFF006E, 0xFF3A86FF)
    artBg(EffectType.BG2_ART_POP, "Pop art", 0xFFFB5607, 0xFFFF006E, 0xFF8338EC)
    artBg(EffectType.BG2_ART_CHALK, "Chalkboard 2", 0xFF1B3B2B, 0xFF2D5A43, 0xFFE9ECEF)
    artBg(EffectType.BG2_ART_INK, "Ink wash", 0xFFF8F9FA, 0xFFADB5BD, 0xFF212529)
    artBg(EffectType.BG2_ART_OIL, "Oil canvas", 0xFF264653, 0xFF2A9D8F, 0xFFE9C46A)
    artBg(EffectType.BG2_ART_WATERCOLOR, "Watercolor", 0xFFFFC8DD, 0xFFBDE0FE, 0xFFA2D2FF)
    artBg(EffectType.BG2_ART_SKETCH, "Sketchbook", 0xFFFFFDF7, 0xFFDEE2E6, 0xFF495057)
    artBg(EffectType.BG2_ART_STAINED, "Stained art", 0xFF141418, 0xFFFF006E, 0xFF00F5D4)
    artBg(EffectType.BG2_ART_GRAFFITI, "Graffiti wall", 0xFF2B2D42, 0xFFFF006E, 0xFF00F5D4)
    artBg(EffectType.BG2_ART_MEMPHIS, "Memphis 2", 0xFFFFF3B0, 0xFF335C67, 0xFFE09F3E)
}
