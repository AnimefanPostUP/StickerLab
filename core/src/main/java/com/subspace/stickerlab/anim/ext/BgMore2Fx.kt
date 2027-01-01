package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.EffectGroup
import com.subspace.stickerlab.data.EffectType
import com.subspace.stickerlab.data.ModBlend
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * 25 Nature, Sky, Weather & Ocean Background Effects (ext/BgMore2Fx.kt).
 */

internal fun GenReg.bgMore2Fx() {
    val B = EffectGroup.BACKGROUND

    fun bgField(
        type: EffectType, label: String, about: String,
        c1: Long, c2: Long, c3: Long = 0xFFFFFFFF,
        fn: Gx.(Float, Float) -> Int,
    ) = fx(
        type, label, B, about,
        listOf(amount("Strength", 1f), size(), speed("Drift / loop", -4, 4, 1)),
        field(160) { if (amt <= 0f) null else FieldFn { x, y -> fade(fn(x, y), amt) } },
        colors = listOf(col("c1", "Sky / Top", c1), col("c2", "Mid", c2), col("c3", "Accent", c3)),
        blend = ModBlend.OVER, clip = false,
    )

    bgField(EffectType.BG_TWILIGHT_GRADIENT, "Twilight sky", "A smooth dusk sky transitioning from deep indigo to warm rose.", 0xFF141852, 0xFF5941A9, 0xFFFF8C61) { _, y ->
        val ny = cl(y / max(1f, h.toFloat()) + 0.06f * sin(TAU * sp * t))
        if (ny < 0.55f) mix(col("c1"), col("c2"), ny / 0.55f) else mix(col("c2"), col("c3"), (ny - 0.55f) / 0.45f)
    }

    bgField(EffectType.BG_SUNSET_HORIZON, "Golden sunset", "A glowing setting sun over a warm shimmering horizon.", 0xFF2B1055, 0xFFFF5E5B, 0xFFFFE66D) { x, y ->
        val ny = y / max(1f, h.toFloat())
        val d = sqrt((x - cx) * (x - cx) + (y - h * 0.58f) * (y - h * 0.58f)) / max(1f, min(w, h) * 0.25f)
        val sun = sm(1.1f, 0.85f, d) * (0.85f + 0.15f * sin(TAU * sp * t))
        mix(mix(col("c1"), col("c2"), cl(ny * 1.4f)), col("c3"), sun)
    }

    bgField(EffectType.BG_CHERRY_BLOSSOM_SKY, "Sakura sky", "Soft pastel spring sky with drifting pink blossom petals.", 0xFFBDE0FE, 0xFFFFC8DD, 0xFFFFAFCC) { x, y ->
        val ny = cl(y / max(1f, h.toFloat()))
        val sky = mix(col("c1"), col("c2"), ny * 0.65f)
        val p1 = fbm(x / max(1f, w * 0.15f) - sp * t, y / max(1f, h * 0.15f) - sp * t, 2)
        mix(sky, col("c3"), sm(0.68f, 0.82f, p1))
    }

    bgField(EffectType.BG_AUTUMN_FOREST_BG, "Autumn canopy", "Warm amber, crimson, and gold autumn foliage.", 0xFF582F0E, 0xFFCA6702, 0xFFEE9B00) { x, y ->
        val sc = max(14f, (0.06f + p("size") * 0.12f) * min(w, h))
        val n0 = fbm(x / sc + cos(TAU * sp * t) * 0.3f, y / sc + sin(TAU * sp * t) * 0.3f, 3)
        if (n0 < 0.5f) mix(col("c1"), col("c2"), n0 * 2f) else mix(col("c2"), col("c3"), (n0 - 0.5f) * 2f)
    }

    bgField(EffectType.BG_NORTHERN_LIGHTS, "Northern lights", "Shimmering green and violet aurora curtains in the night sky.", 0xFF050814, 0xFF00F59B, 0xFF8338EC) { x, y ->
        val nx = x / max(1f, w.toFloat()); val ny = y / max(1f, h.toFloat())
        val wave = sin(TAU * (nx * 2f + sp * t)) * 0.15f + 0.45f
        val cur = exp(-((ny - wave) / 0.2f).let { it * it })
        mix(col("c1"), mix(col("c2"), col("c3"), nx), cur)
    }

    bgField(EffectType.BG_STORM_CLOUDS, "Stormy clouds", "Moody rolling thunderclouds with occasional distant lightning.", 0xFF1B263B, 0xFF415A77, 0xFFE0FBFC) { x, y ->
        val sc = max(20f, (0.1f + p("size") * 0.18f) * min(w, h))
        val c0 = fbm(x / sc - sp * t * 2f, y / sc, 4)
        val fl = (0.5f + 0.5f * sin(TAU * sp * t * 2f)).let { it * it * it * it } * 0.35f
        mix(mix(col("c1"), col("c2"), c0), col("c3"), fl * c0)
    }

    bgField(EffectType.BG_RAINBOW_MIST, "Rainbow mist", "Dreamy pastel rainbow mist drifting softly.", 0xFFFF9AA2, 0xFFB5EAD7, 0xFFC7CEEA) { x, y ->
        val q = fr((x + y) / max(1f, (w + h) * 0.6f) - sp * t * 0.5f)
        fromHsv(q, 0.45f, 0.96f, 255)
    }

    bgField(EffectType.BG_CORAL_REEF_SEA, "Coral reef water", "Bright turquoise tropical water with gentle surface ripples.", 0xFF0077B6, 0xFF00B4D8, 0xFF90E0EF) { x, y ->
        val (f1, f2) = vor(x / max(14f, min(w, h) * 0.1f) + cos(TAU * sp * t) * 0.3f, y / max(14f, min(w, h) * 0.1f) + sin(TAU * sp * t) * 0.3f, 1f)
        val c = sm(0.25f, 0.02f, f2 - f1)
        mix(mix(col("c1"), col("c2"), cl(y / max(1f, h.toFloat()))), col("c3"), c * 0.65f)
    }

    bgField(EffectType.BG_DEEP_ABYSS, "Deep ocean abyss", "Dark bioluminescent deep sea with drifting light motes.", 0xFF020814, 0xFF062840, 0xFF00F5D4) { x, y ->
        val ny = cl(y / max(1f, h.toFloat()))
        val n0 = fbm(x / max(10f, min(w, h) * 0.08f), y / max(10f, min(w, h) * 0.08f) + sp * t, 6)
        mix(mix(col("c2"), col("c1"), ny), col("c3"), sm(0.72f, 0.88f, n0))
    }

    bgField(EffectType.BG_SUNLIT_MEADOW, "Sunlit meadow", "Fresh spring green grass and warm sunlit sky.", 0xFF90E0EF, 0xFF52B788, 0xFF2D6A4F) { x, y ->
        val ny = y / max(1f, h.toFloat())
        val hill = 0.55f + 0.08f * sin(TAU * (x / max(1f, w.toFloat()) + sp * t * 0.25f))
        if (ny < hill) col("c1") else mix(col("c2"), col("c3"), cl((ny - hill) / 0.45f))
    }

    bgField(EffectType.BG_DESERT_MIRAGE, "Desert dunes", "Warm golden sand dunes under a shimmering desert sky.", 0xFFFFD166, 0xFFF4A261, 0xFFE76F51) { x, y ->
        val ny = y / max(1f, h.toFloat())
        val d1 = 0.5f + 0.07f * sin(TAU * (x / max(1f, w.toFloat()) * 1.5f + sp * t * 0.2f))
        val d2 = 0.72f + 0.06f * cos(TAU * (x / max(1f, w.toFloat()) * 2f - sp * t * 0.2f))
        when {
            ny > d2 -> col("c3")
            ny > d1 -> col("c2")
            else -> col("c1")
        }
    }

    bgField(EffectType.BG_SNOWY_TWILIGHT, "Snowy twilight", "Crisp winter dusk with softly falling snow.", 0xFF1D2D44, 0xFF3E5C76, 0xFFF0EBD8) { x, y ->
        val ny = cl(y / max(1f, h.toFloat()))
        val sn = vnoise(x / 6f - sp * t * 2f, y / 6f - sp * t * 3f, 2)
        mix(mix(col("c1"), col("c2"), ny), col("c3"), sm(0.76f, 0.9f, sn))
    }

    bgField(EffectType.BG_BAMBOO_GROVE, "Bamboo grove", "Vertical green bamboo stalks swaying gently in mist.", 0xFFD8F3DC, 0xFF52B788, 0xFF1B4332) { x, y ->
        val bw = max(10f, (0.04f + p("size") * 0.08f) * min(w, h))
        val sw = sin(TAU * (sp * t + y / max(1f, h.toFloat()) * 0.3f)) * bw * 0.2f
        val q = abs(fr((x + sw) / bw) - 0.5f)
        val node = abs(fr(y / (bw * 2.5f)) - 0.5f) < 0.04f
        if (q < 0.22f) (if (node) col("c3") else col("c2")) else col("c1")
    }

    bgField(EffectType.BG_VOLCANO_GLOW, "Volcanic glow", "Molten magma glow rising from below through dark ash.", 0xFF160B0A, 0xFF9E1B1B, 0xFFFF7B00) { x, y ->
        val ny = cl(y / max(1f, h.toFloat()))
        val n0 = fbm(x / max(12f, min(w, h) * 0.09f), y / max(12f, min(w, h) * 0.09f) + sp * t, 5)
        mix(col("c1"), mix(col("c2"), col("c3"), n0), cl(ny * 1.2f * n0))
    }

    bgField(EffectType.BG_CRYSTAL_CAVERN, "Crystal cavern", "Faceted amethyst crystal walls shimmering in a dark cave.", 0xFF10002B, 0xFF5A189A, 0xFFC77DFF) { x, y ->
        val sc = max(16f, (0.08f + p("size") * 0.14f) * min(w, h))
        val (f1, f2) = vor(x / sc, y / sc, 1f)
        val gl = 0.5f + 0.5f * sin(TAU * (sp * t + f1 * 2f))
        mix(col("c1"), mix(col("c2"), col("c3"), gl), sm(0.12f, 0.02f, f2 - f1))
    }

    bgField(EffectType.BG_UNDERWATER_RAYS, "Underwater sunbeams", "Diagonal sunbeams piercing through deep blue water.", 0xFF03045E, 0xFF0077B6, 0xFFCAF0F8) { x, y ->
        val ny = cl(y / max(1f, h.toFloat()))
        val ray = 0.5f + 0.5f * sin(TAU * ((x + y * 0.4f) / max(1f, w * 0.25f) - sp * t * 0.5f))
        mix(mix(col("c2"), col("c1"), ny), col("c3"), ray * (1f - ny * 0.7f) * 0.65f)
    }

    bgField(EffectType.BG_FOGGY_PINE_VALLEY, "Misty pine valley", "Layered silhouettes of misty mountain ridges.", 0xFFCAD2C5, 0xFF52796F, 0xFF2F3E46) { x, y ->
        val ny = y / max(1f, h.toFloat())
        val r1 = 0.45f + 0.08f * sin(TAU * (x / max(1f, w.toFloat()) * 2f + sp * t * 0.1f))
        val r2 = 0.7f + 0.07f * cos(TAU * (x / max(1f, w.toFloat()) * 3f - sp * t * 0.1f))
        when {
            ny > r2 -> col("c3")
            ny > r1 -> col("c2")
            else -> col("c1")
        }
    }

    bgField(EffectType.BG_MOONLIT_RIPPLES, "Moonlit lake", "Silver moonbeam shimmering across dark rippling water.", 0xFF0A1128, 0xFF1C2541, 0xFFEAE2B7) { x, y ->
        val ny = cl(y / max(1f, h.toFloat()))
        val rip = 0.5f + 0.5f * sin(TAU * (y / 14f - sp * t))
        val beam = exp(-((x - cx) / max(1f, w * 0.16f)).let { it * it }) * rip
        mix(mix(col("c1"), col("c2"), ny), col("c3"), beam * 0.85f)
    }

    bgField(EffectType.BG_GOLDEN_WHEAT, "Golden wheat field", "Warm swaying golden waves under a clear summer sky.", 0xFF8ECAE6, 0xFFFFB703, 0xFFFB8500) { x, y ->
        val ny = y / max(1f, h.toFloat())
        val sw = sin(TAU * (x / max(1f, w * 0.2f) - sp * t)) * 0.04f
        if (ny < 0.45f + sw) col("c1") else mix(col("c2"), col("c3"), cl((ny - 0.45f) * 1.8f))
    }

    bgField(EffectType.BG_MUSHROOM_GLADE, "Enchanted glade", "Glowing teal and violet forest mist with fairy spores.", 0xFF132A13, 0xFF31572C, 0xFF90F1EF) { x, y ->
        val sp0 = vnoise(x / 10f + cos(TAU * sp * t), y / 10f + sin(TAU * sp * t), 7)
        mix(mix(col("c1"), col("c2"), cl(y / max(1f, h.toFloat()))), col("c3"), sm(0.75f, 0.9f, sp0))
    }

    bgField(EffectType.BG_ICE_GLACIER, "Ice glacier", "Crisp faceted glacial ice blues with bright specular edges.", 0xFFCAF0F8, 0xFF90E0EF, 0xFF0077B6) { x, y ->
        val (f1, f2) = vor(x / max(18f, min(w, h) * 0.12f), y / max(18f, min(w, h) * 0.12f), 1f)
        mix(mix(col("c1"), col("c2"), cl(f1)), col("c3"), sm(0.15f, 0.02f, f2 - f1) * 0.55f)
    }

    bgField(EffectType.BG_LAVA_FLOW_BG, "Molten lava flow", "Slowly churning bright magma rivers between dark basalt.", 0xFF1B1210, 0xFFD00000, 0xFFFFBA08) { x, y ->
        val sc = max(14f, (0.07f + p("size") * 0.12f) * min(w, h))
        val (f1, f2) = vor(x / sc + cos(TAU * sp * t) * 0.2f, y / sc + sin(TAU * sp * t) * 0.2f, 1f)
        val cr = sm(0.22f, 0.02f, f2 - f1)
        mix(col("c1"), mix(col("c2"), col("c3"), cr), cr)
    }

    bgField(EffectType.BG_TROPICAL_PALMS, "Tropical sunset", "Vibrant coral-orange sky with warm lagoon reflections.", 0xFFFF595E, 0xFFFFCA3A, 0xFF1982C4) { _, y ->
        val ny = cl(y / max(1f, h.toFloat()))
        if (ny < 0.6f) mix(col("c1"), col("c2"), ny / 0.6f) else col("c3")
    }

    bgField(EffectType.BG_STARRY_CAMP, "Starry night sky", "Deep midnight sky filled with twinkling stars.", 0xFF080B1A, 0xFF141B38, 0xFFFFFFFF) { x, y ->
        val st = hash(x.toInt(), y.toInt(), 9)
        val tw = if (st > 0.985f) 0.5f + 0.5f * sin(TAU * (sp * t + st * 10f)) else 0f
        mix(mix(col("c1"), col("c2"), cl(y / max(1f, h.toFloat()))), col("c3"), tw)
    }

    bgField(EffectType.BG_CANYON_DUSK, "Red canyon dusk", "Terraced red-rock canyon silhouettes at sunset.", 0xFF370617, 0xFF9D0208, 0xFFF48C06) { x, y ->
        val ny = y / max(1f, h.toFloat())
        val step = floor((ny + 0.04f * sin(TAU * (x / max(1f, w.toFloat()) * 2f + sp * t * 0.1f))) * 4f) / 3f
        if (step < 0.5f) mix(col("c3"), col("c2"), step * 2f) else mix(col("c2"), col("c1"), (step - 0.5f) * 2f)
    }
}

