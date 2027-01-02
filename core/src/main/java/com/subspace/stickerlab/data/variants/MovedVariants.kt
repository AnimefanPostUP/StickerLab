package com.subspace.stickerlab.data.variants

import com.subspace.stickerlab.data.EffectType.*
import com.subspace.stickerlab.data.FxFamily
import com.subspace.stickerlab.data.family
import com.subspace.stickerlab.data.v

/** Effects that go by how bones and Grid physics move, stretch and squeeze the picture (anim/WarpNodes.kt). */
internal val movedVariants: List<FxFamily> = listOf(
    family(
        MOVE_BLUR,
        v("Ghostly smear", MOVE_BLUR, "amount" to 1.6f, "flag" to 1, "window" to 2),
    ),
    family(
        MOVE_STREAKS,
        v("Fine hair", MOVE_STREAKS, "size" to 0.1f, "amount" to 1.2f),
        v("Thick paint", MOVE_STREAKS, "size" to 0.9f, "extra" to 0.2f, "window" to 2),
    ),
    family(
        MOVE_SPLIT,
        v("Torn apart", MOVE_SPLIT, "amount" to 1.8f, "window" to 2),
    ),
    family(
        MOVE_GLOW,
        v("Ember heat", MOVE_GLOW, "react" to 0, "extra" to 0.5f, "amount" to 1.2f, colors = mapOf("c1" to 0xFFB01E00, "c2" to 0xFFFFA630)),
        v("Strained and lit", MOVE_GLOW, "react" to 3, "amount" to 1.1f, colors = mapOf("c1" to 0xFF7B1FA2, "c2" to 0xFFFF6EC7)),
    ),
    family(
        MOVE_FADE,
        v("Blown to dust", MOVE_FADE, "extra" to 1, "size" to 0.12f, "amount" to 1),
    ),
    family(
        STRAIN_COLORS,
        v("Flat colors", STRAIN_COLORS, "flag" to 0, "amount" to 1),
        v("Mood skin", STRAIN_COLORS, "sens" to 2, colors = mapOf("c1" to 0xFFFFD23F, "c2" to 0xFF2BB673)),
    ),
    family(
        STRAIN_WRINKLES,
        v("Latex", STRAIN_WRINKLES, "amount" to 0.25f, "extra" to 1, "size" to 0.7f),
        v("Crumpled cloth", STRAIN_WRINKLES, "amount" to 1, "extra" to 0, "size" to 0.15f, "sens" to 1.6f),
    ),
    family(
        STRAIN_TEAR,
        v("Frayed fabric", STRAIN_TEAR, "size" to 0.12f, "extra" to 0.15f, "sens" to 1.5f),
        v("Lava cracks", STRAIN_TEAR, "extra" to 1, "react" to 3, colors = mapOf("c1" to 0xFFFF7A1A)),
    ),
)
