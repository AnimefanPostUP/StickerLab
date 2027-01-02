package com.subspace.stickerlab.anim

import android.graphics.Path
import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ModBlend
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * 25 Party, Cute, Food, Paper & Texture Background Effects (ext/BgMore4Fx.kt).
 */

internal fun GenReg.bgMore4Fx() {
    val B = EffectGroup.BACKGROUND
    /** The names of the colors of the ones made of lines ([linesBg]). */
    val LINES = listOf("Base", "Pattern", "Accent")

    fun bgField(
        type: EffectType, label: String, about: String,
        c1: Long, c2: Long, c3: Long = 0xFFFFFFFF,
        fn: Gx.(Float, Float) -> Int,
    ) = fx(
        type, label, B, about,
        listOf(amount("Strength", 1f), size(), speed("Speed / loop", -4, 4, 1)),
        field(160) { if (amt <= 0f) null else FieldFn { x, y -> fade(fn(x, y), amt) } },
        colors = listOf(col("c1", "Base", c1), col("c2", "Pattern", c2), col("c3", "Accent", c3)),
        blend = ModBlend.OVER, clip = false,
    )

    bgField(EffectType.BG_PASTEL_HEARTS, "Pastel hearts", "Cute floating pastel hearts tiling softly.", 0xFFFFE5EC, 0xFFFF8FAB, 0xFFFB6F92) { x, y ->
        val sc = max(14f, (0.07f + p("size") * 0.12f) * min(w, h))
        val fx = fr(x / sc) - 0.5f; val fy = -(fr(y / sc - sp * t) - 0.5f)
        val ax = abs(fx); val d = sqrt(ax * ax + (fy - 0.15f * ax) * (fy - 0.15f * ax))
        mix(col("c1"), col("c2"), sm(0.32f, 0.25f, d))
    }

    bgField(EffectType.BG_FLOATING_STARS, "Dreamy stars", "Twinkling four-point stars on a soft lavender backdrop.", 0xFF2B1E4A, 0xFFFFD166, 0xFFFFFFFF) { x, y ->
        val sc = max(12f, (0.06f + p("size") * 0.12f) * min(w, h))
        val ix = floor(x / sc).toInt(); val iy = floor(y / sc).toInt()
        val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc) - 0.5f
        val d = abs(fx) * abs(fy)
        val tw = 0.5f + 0.5f * sin(TAU * (sp * t + hash(ix, iy)))
        mix(col("c1"), mix(col("c2"), col("c3"), tw), sm(0.03f, 0.005f, d) * tw)
    }

    bgField(EffectType.BG_CONFETTI_PARTY_BG, "Party confetti", "Colorful confetti pieces falling in a festive loop.", 0xFF1A1B2E, 0xFFFF4D6D, 0xFF4CC9F0) { x, y ->
        val sc = max(10f, (0.05f + p("size") * 0.08f) * min(w, h))
        val ix = floor(x / sc).toInt(); val iy = floor((y / sc - sp * t * 2f)).toInt()
        val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc - sp * t * 2f) - 0.5f
        val h0 = hash(ix, iy, 2)
        if (h0 > 0.68f && max(abs(fx), abs(fy)) < 0.26f) fromHsv(h0, 0.85f, 1f, 255) else col("c1")
    }

    bgField(EffectType.BG_BUBBLE_POP_BG, "Soap bubbles", "Translucent iridescent soap bubbles rising gently.", 0xFF102542, 0xFF48CAE4, 0xFFFFFFFF) { x, y ->
        val sc = max(16f, (0.08f + p("size") * 0.14f) * min(w, h))
        val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc + sp * t) - 0.5f
        val d = sqrt(fx * fx + fy * fy)
        val rim = sm(0.06f, 0.01f, abs(d - 0.34f))
        mix(col("c1"), mix(col("c2"), col("c3"), rim), rim)
    }

    bgField(EffectType.BG_SPARKLE_DREAM, "Sparkle dream", "Soft pastel gradient with shimmering starlight.", 0xFFFFC8DD, 0xFFBDE0FE, 0xFFFFFFFF) { x, y ->
        val ny = cl(y / max(1f, h.toFloat()))
        val sp0 = vnoise(x / 8f, y / 8f, 4) * (0.5f + 0.5f * sin(TAU * (sp * t + x / 20f)))
        mix(mix(col("c1"), col("c2"), ny), col("c3"), sm(0.7f, 0.9f, sp0))
    }

    linesBg(EffectType.BG_MUSIC_NOTES_BG, "Music staff", "Clean sheet-music staff lines scrolling smoothly.", 0xFFFFFBF2, 0xFF2B2D42, 0xFFFF4D6D, LINES) { x, y, lp ->
        val sc = max(16f, min(w, h) * 0.12f)
        val fy = fr(y / sc)
        val line = lp.cover(fy * 5f, x / sc * 5f, 0.04f, 0.01f)
        mix(col("c1"), col("c2"), line * 0.5f)
    }

    bgField(EffectType.BG_PAW_PRINTS_BG, "Paw prints", "Cute staggered paw prints on a warm cream backdrop.", 0xFFFFF3E0, 0xFF6D4C41, 0xFFFFAB91) { x, y ->
        val sc = max(16f, (0.08f + p("size") * 0.12f) * min(w, h))
        val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc - sp * t) - 0.5f
        val d = sqrt(fx * fx + fy * fy)
        mix(col("c1"), col("c2"), sm(0.22f, 0.16f, d))
    }

    bgField(EffectType.BG_EMOJI_PATTERN_BG, "Smiley grid", "Cheerful yellow smiley circles in a clean grid.", 0xFFFFF8E1, 0xFFFFCA28, 0xFF3E2723) { x, y ->
        val sc = max(14f, (0.07f + p("size") * 0.12f) * min(w, h))
        val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc - sp * t * 0.5f) - 0.5f
        val d = sqrt(fx * fx + fy * fy)
        if (d < 0.34f) col("c2") else col("c1")
    }

    bgField(EffectType.BG_DONUT_SPRINKLES, "Donut sprinkles", "Sweet pastel frosting covered in rainbow sprinkles.", 0xFFFFD6E0, 0xFFFF4D6D, 0xFF4CC9F0) { x, y ->
        val sc = max(10f, (0.05f + p("size") * 0.08f) * min(w, h))
        val ix = floor(x / sc).toInt(); val iy = floor(y / sc).toInt()
        val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc) - 0.5f
        val h0 = hash(ix, iy, 6)
        if (h0 > 0.65f && abs(fx) < 0.3f && abs(fy) < 0.12f) fromHsv(fr(h0 + sp * t * 0.25f), 0.85f, 1f, 255) else col("c1")
    }

    bgField(EffectType.BG_PIZZA_PARTY_BG, "Pepperoni cheese", "Melted golden cheese with spicy pepperoni slices.", 0xFFFFD166, 0xFFD62828, 0xFFF77F00) { x, y ->
        val sc = max(16f, (0.08f + p("size") * 0.14f) * min(w, h))
        val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc - sp * t * 0.5f) - 0.5f
        mix(col("c1"), col("c2"), sm(0.28f, 0.22f, sqrt(fx * fx + fy * fy)))
    }

    bgField(EffectType.BG_BOBA_PEARLS_BG, "Milk tea boba", "Creamy brown-sugar milk tea with dark tapioca pearls.", 0xFFF3E5D8, 0xFFDDB892, 0xFF2B1B17) { x, y ->
        val ny = cl(y / max(1f, h.toFloat()))
        val sc = max(12f, (0.06f + p("size") * 0.1f) * min(w, h))
        val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc) - 0.5f
        val pearl = if (ny > 0.62f) sm(0.32f, 0.26f, sqrt(fx * fx + fy * fy)) else 0f
        mix(mix(col("c1"), col("c2"), ny), col("c3"), pearl)
    }

    bgField(EffectType.BG_ICE_CREAM_SWIRL, "Soft-serve swirl", "Smooth swirling pastel strawberry and vanilla ribbons.", 0xFFFFF0F5, 0xFFFF8FAB, 0xFFFFC2D1) { x, y ->
        val q = 0.5f + 0.5f * sin(TAU * ((x + y) / max(1f, min(w, h) * 0.3f) - sp * t))
        mix(col("c1"), col("c2"), q)
    }

    bgField(EffectType.BG_WATERMELON_SLICE, "Watermelon", "Juicy pink watermelon flesh with crisp dark seeds.", 0xFFFF4D6D, 0xFF2D6A4F, 0xFF14141C) { x, y ->
        val ny = y / max(1f, h.toFloat())
        if (ny > 0.85f) col("c2") else {
            val sc = max(14f, min(w, h) * 0.1f)
            val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc) - 0.5f
            if (abs(fx) < 0.1f && abs(fy) < 0.18f) col("c3") else col("c1")
        }
    }

    bgField(EffectType.BG_CRUMPLED_PAPER_BG, "Crumpled paper", "Textured creased paper with soft light and shadow facets.", 0xFFF8F9FA, 0xFFDEE2E6, 0xFFADB5BD) { x, y ->
        val sc = max(16f, (0.08f + p("size") * 0.14f) * min(w, h))
        val (f1, f2) = vor(x / sc, y / sc, 1f)
        mix(col("c1"), col("c2"), cl((f2 - f1) * 1.4f))
    }

    linesBg(EffectType.BG_NOTEBOOK_LINES, "Ruled notebook", "Classic lined school notebook paper with a red margin.", 0xFFFFFDF7, 0xFF90CAF9, 0xFFEF5350, LINES) { x, y, lp ->
        val sc = max(12f, (0.05f + p("size") * 0.08f) * min(w, h))
        val line = lp.cover(y / sc, x / sc, 0.06f, 0.01f)
        val margin = sm(2f * lp.w, 0.5f * lp.w, abs(x - w * 0.14f))
        mix(mix(col("c1"), col("c2"), line * 0.7f), col("c3"), margin * 0.8f)
    }

    linesBg(EffectType.BG_GRAPH_PAPER_BG, "Graph paper", "Crisp engineering graph paper with major and minor grid lines.", 0xFFFCFDFD, 0xFFA5D8FF, 0xFF4DABF7, LINES) { x, y, lp ->
        val sc = max(8f, (0.04f + p("size") * 0.06f) * min(w, h))
        val lx = lp.cover(x / sc, y / sc, 0.07f, 0.01f)
        val ly = lp.cover(y / sc, x / sc, 0.07f, 0.01f)
        mix(col("c1"), col("c2"), max(lx, ly) * 0.65f)
    }

    linesBg(EffectType.BG_BLUEPRINT_GRID_BG, "Blueprint grid", "Architectural cyanotype blueprint paper with white grid lines.", 0xFF0B3C78, 0xFF1557A0, 0xFFE6F2FF, LINES) { x, y, lp ->
        val sc = max(10f, (0.05f + p("size") * 0.08f) * min(w, h))
        val lx = lp.cover(x / sc, y / sc, 0.06f, 0.01f)
        val ly = lp.cover(y / sc, x / sc, 0.06f, 0.01f)
        mix(col("c1"), col("c3"), max(lx, ly) * 0.55f)
    }

    bgField(EffectType.BG_DENIM_WEAVE_BG, "Denim weave", "Diagonal indigo denim twill texture.", 0xFF1D3557, 0xFF2B4C7E, 0xFF8D99AE) { x, y ->
        val q = fr((x + y) / 4f)
        mix(col("c1"), col("c2"), q)
    }

    bgField(EffectType.BG_KNITTED_SWEATER_BG, "Knitted sweater", "Cozy chevron-like knitted yarn loops.", 0xFF9E2A2B, 0xFFE09F3E, 0xFFFFF3B0) { x, y ->
        val sc = max(8f, (0.04f + p("size") * 0.08f) * min(w, h))
        val q = fr(y / sc + abs(fr(x / sc) - 0.5f))
        mix(col("c1"), col("c2"), q)
    }

    bgField(EffectType.BG_WOOD_GRAIN_BG, "Warm wood grain", "Natural flowing timber grain rings.", 0xFF8D5524, 0xFFC68642, 0xFF4A2511) { x, y ->
        val n0 = fbm(x / max(12f, min(w, h) * 0.1f), y / max(40f, min(w, h) * 0.4f), 3)
        val q = 0.5f + 0.5f * sin(TAU * (x / 18f + n0 * 2.5f))
        mix(col("c1"), col("c2"), q)
    }

    bgField(EffectType.BG_MARBLE_SWIRL_BG, "Carrara marble", "Elegant white marble with soft dark mineral veins.", 0xFFF8F9FA, 0xFFCED4DA, 0xFF495057) { x, y ->
        val sc = max(16f, (0.08f + p("size") * 0.14f) * min(w, h))
        val n0 = fbm(x / sc, y / sc, 4)
        val vein = sm(0.15f, 0.02f, abs(sin(TAU * (x / (sc * 2f) + n0 * 2f))))
        mix(col("c1"), col("c3"), vein * 0.65f)
    }

    bgField(EffectType.BG_GOLD_FOIL_BG, "Brushed gold foil", "Shimmering metallic gold foil with sweeping highlight.", 0xFFB07D2B, 0xFFF5C855, 0xFFFFF8D6) { x, y ->
        val q = 0.5f + 0.5f * sin(TAU * ((x + y) / max(1f, (w + h) * 0.5f) - sp * t))
        mix(col("c1"), mix(col("c2"), col("c3"), q), q)
    }

    bgField(EffectType.BG_COMIC_HALFTONE_BG, "Pop-art halftone", "Bold comic-book halftone dots gradient.", 0xFFFFBE0B, 0xFFFF006E, 0xFF3A86FF) { x, y ->
        val sc = max(8f, (0.04f + p("size") * 0.08f) * min(w, h))
        val fx = fr(x / sc) - 0.5f; val fy = fr(y / sc) - 0.5f
        val r = 0.12f + 0.32f * cl(y / max(1f, h.toFloat()))
        mix(col("c1"), col("c2"), sm(r + 0.05f, r - 0.05f, sqrt(fx * fx + fy * fy)))
    }

    bgField(EffectType.BG_CHALKBOARD_BG, "Dusty chalkboard", "Matte dark green chalkboard with soft chalk dust.", 0xFF1B3B2B, 0xFF2D5A43, 0xFFE9ECEF) { x, y ->
        val d = fbm(x / max(14f, min(w, h) * 0.12f), y / max(14f, min(w, h) * 0.12f), 5)
        mix(col("c1"), col("c2"), d)
    }

    bgField(EffectType.BG_FIREWORK_NIGHT_BG, "Firework bursts", "Bright blooming firework bursts in a midnight sky.", 0xFF060818, 0xFFFF4D6D, 0xFFFFD166) { x, y ->
        val r = sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / max(1f, min(w, h) * 0.45f)
        val ph = fr(sp * t)
        val ring = exp(-((r - ph) / 0.08f).let { it * it }) * (1f - ph)
        mix(col("c1"), mix(col("c2"), col("c3"), ph), ring)
    }
}

