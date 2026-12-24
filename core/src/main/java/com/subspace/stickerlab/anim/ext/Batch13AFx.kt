package com.subspace.stickerlab.anim

import com.subspace.stickerlab.data.ModGroup
import com.subspace.stickerlab.data.ModType

/** PLACEHOLDERS: each `recolor { null }` is to be replaced by the real effect. */
internal fun GenReg.batch13AFx() {
    fx(
        ModType.BLOCK_STACK_FALL, "Falling blocks stack", ModGroup.OVERLAY,
        "Colored tetromino shapes falling into rows.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PONG_RALLY, "Pong ball rally", ModGroup.OVERLAY,
        "Two paddles and a bouncing square ball.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.SNAKE_GRID, "Snake trail grid", ModGroup.OVERLAY,
        "A growing snake of squares crawling around the edge.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.PLATFORM_COINS, "Platformer coins row", ModGroup.OVERLAY,
        "Spinning coins hovering in a row.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.HEARTS_ROW, "Health hearts row", ModGroup.OVERLAY,
        "Row of hearts that empty and refill.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.XP_ORBS, "Xp orbs", ModGroup.OVERLAY,
        "Green orbs flying into the element.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.LOOT_BEAM, "Loot beam", ModGroup.OVERLAY,
        "A colored light pillar over the element with sparkles.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.MINIMAP_CORNER, "Minimap corner", ModGroup.OVERLAY,
        "A small radar map with blips in a corner.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.RADAR_SWEEP_SCREEN, "Radar sweep screen", ModGroup.OVERLAY,
        "A rotating green sweep with fading echoes.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.QUEST_BANNER, "Quest complete banner", ModGroup.OVERLAY,
        "A banner swooping in with sparkles.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.CAPTURE_CORNERS, "Capture frame corners", ModGroup.OVERLAY,
        "Corner brackets snapping around the element.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.FACE_SCAN_MESH, "Face scan mesh", ModGroup.OVERLAY,
        "A triangle mesh with dots that traces the element.",
        listOf(amount()), recolor { null },
    )
    fx(
        ModType.DATA_TAGS, "Data tags float", ModGroup.OVERLAY,
        "Small labels with lines pointing at spots.",
        listOf(amount()), recolor { null },
    )
}
