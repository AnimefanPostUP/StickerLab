package com.subspace.stickerlab.data.variants

import com.subspace.stickerlab.data.EffectType.*
import com.subspace.stickerlab.data.FxFamily
import com.subspace.stickerlab.data.family
import com.subspace.stickerlab.data.v

/** Bubbles that flow around the elements (ext/FlowBubblesFx.kt). */
internal val flowBubbleVariants: List<FxFamily> = listOf(
    family(
        SIM_BUBBLES,
        v("Rising past it", SIM_BUBBLES, "flow" to 0, "count" to 70, "size" to 0.3f, "look" to 1),
        v("Foam coat", SIM_BUBBLES, "flow" to 3, "count" to 130, "size" to 0.35f, "gap" to 0.1f, "wobble" to 0.1f),
        v("Blown out of it", SIM_BUBBLES, "flow" to 2, "count" to 40, "size" to 0.5f, "speed" to 1),
        v("Bubble whirl", SIM_BUBBLES, "flow" to 4, "count" to 70, "size" to 0.25f, "gap" to 0.15f, "look" to 1),
        v("Sparkling water", SIM_BUBBLES, "flow" to 0, "count" to 150, "size" to 0.06f, "speed" to 3, "look" to 1, "wobble" to 0.15f, "gap" to 0.02f),
        v("Cartoon bubbles", SIM_BUBBLES, "look" to 2, "count" to 28, "size" to 0.55f, colors = mapOf("tint" to 0xFF8FDCFF, "rim" to 0xFF1B4F8F)),
        v("Neon bubbles", SIM_BUBBLES, "look" to 3, "count" to 34, colors = mapOf("tint" to 0xFFFF3DCB, "rim" to 0xFF38E1FF)),
        v("Slime around it", SIM_BUBBLES, "look" to 4, "count" to 70, "size" to 0.5f, "gap" to 0.08f, "wobble" to 0.4f, colors = mapOf("tint" to 0xFFA6F03C, "rim" to 0xFF2E9E1F)),
    ),
    family(
        SIM_BUBBLES_BG,
        v("Lava lamp", SIM_BUBBLES_BG, "look" to 4, "count" to 26, "size" to 1f, "mixed" to 0.6f, "wobble" to 0.5f, colors = mapOf("tint" to 0xFFFF8A3D, "rim" to 0xFFD81E5B, "light" to 0xFFFFE6A8)),
        v("Under water", SIM_BUBBLES_BG, "look" to 1, "count" to 110, "size" to 0.2f, "speed" to 2),
        v("Soap bubbles in the wind", SIM_BUBBLES_BG, "angle" to -20, "count" to 32, "size" to 0.75f, "wobble" to 0.6f),
        v("Cartoon stream", SIM_BUBBLES_BG, "look" to 2, "count" to 45, "size" to 0.45f, colors = mapOf("tint" to 0xFF8FDCFF, "rim" to 0xFF1B4F8F)),
        v("Neon stream", SIM_BUBBLES_BG, "look" to 3, "count" to 50, colors = mapOf("tint" to 0xFFFF3DCB, "rim" to 0xFF38E1FF)),
    ),
)
